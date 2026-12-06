package com.weixuan.reports.service;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.apache.commons.io.IOUtils;
import org.codehaus.jackson.map.ObjectMapper;
import org.codehaus.jackson.type.TypeReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 元数据持久化存储：数据源定义 / 数据集定义。
 * 支持双后端：weixuan.storage.type=db（默认，数据库）| file（旧 JSON 文件）。
 *
 * @author weixuan
 */
@Service
public class MetaStoreService {
    private static final String META_DIR = "weixuan-meta";
    private static final String DATASOURCE_FILE = "datasources.json";
    private static final String DATASET_FILE = "datasets.json";
    private static final String DICT_FILE = "dicts.json";
    private static final String TABLE_DATASOURCE = "weixuan_report_datasource";
    private static final String TABLE_DATASET = "weixuan_report_dataset";
    private static final String TABLE_DICT = "weixuan_report_dict";

    private final ObjectMapper mapper = new ObjectMapper();

    @Autowired(required = false)
    private DbStoreService dbStore;

    @Autowired
    private CryptoService crypto;

    @Value("${weixuan.storage.type:db}")
    private String storageType;

    /** 字典表一旦确认存在就不再重复探测；不存在时每次重试，建表后无需重启 */
    private volatile boolean dictTableReady;

    private boolean useDb() {
        return dbStore != null && !"file".equalsIgnoreCase(storageType);
    }

    /** 敏感字段：入库存密文，读出解密 */
    private static final String[] SECRET_FIELDS = { "password", "token", "accessToken", "secret" };

    @SuppressWarnings("unchecked")
    private Map<String, Object> copyForStore(Map<String, Object> src, boolean encrypt) {
        Map<String, Object> out = new java.util.LinkedHashMap<String, Object>(src);
        for (String f : SECRET_FIELDS) {
            Object v = out.get(f);
            if (v == null) continue;
            String s = String.valueOf(v);
            if (s.length() == 0) continue;
            out.put(f, encrypt ? crypto.encrypt(s) : crypto.decrypt(s));
        }
        // 请求头里的 Authorization / Token 也加密（headers 是 Map 或 List<Map>）
        Object headers = out.get("headers");
        if (headers instanceof Map) {
            Map<String, Object> h = new java.util.LinkedHashMap<String, Object>((Map<String, Object>) headers);
            for (Map.Entry<String, Object> e : h.entrySet()) {
                if (isSecretHeader(e.getKey())) e.setValue(encrypt ? crypto.encrypt(String.valueOf(e.getValue())) : crypto.decrypt(String.valueOf(e.getValue())));
            }
            out.put("headers", h);
        }
        return out;
    }
    private boolean isSecretHeader(String name) {
        if (name == null) return false;
        String n = name.toLowerCase();
        return n.contains("authorization") || n.contains("token") || n.contains("secret") || n.contains("cookie");
    }

    /** 数据源列表（敏感字段解密回明文供前端显示） */
    public List<Map<String, Object>> listDatasources() {
        List<Map<String, Object>> list = useDb() ? dbStore.listMeta(TABLE_DATASOURCE) : read(DATASOURCE_FILE);
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> item : list) if (item != null) out.add(copyForStore(item, false));
        return out;
    }

    /** 数据集列表 */
    public List<Map<String, Object>> listDatasets() {
        return useDb() ? dbStore.listMeta(TABLE_DATASET) : read(DATASET_FILE);
    }

    /** 保存数据源（敏感字段加密入库） */
    @SuppressWarnings("unchecked")
    public Map<String, Object> saveDatasource(Map<String, Object> item) {
        if (item.get("id") == null || String.valueOf(item.get("id")).trim().length() == 0) {
            item.put("id", UUID.randomUUID().toString().replace("-", ""));
        }
        Map<String, Object> toStore = copyForStore(item, true);
        if (useDb()) { dbStore.saveMeta(TABLE_DATASOURCE, toStore); return item; }
        return save(DATASOURCE_FILE, toStore);
    }

    /** 保存数据集（无 id 则新建） */
    @SuppressWarnings("unchecked")
    public Map<String, Object> saveDataset(Map<String, Object> item) {
        if (useDb()) {
            if (item.get("id") == null || String.valueOf(item.get("id")).trim().length() == 0) {
                item.put("id", UUID.randomUUID().toString().replace("-", ""));
            }
            dbStore.saveMeta(TABLE_DATASET, item);
            return item;
        }
        return save(DATASET_FILE, item);
    }

    /** 删除数据源，同时删除其下的数据集 */
    public void deleteDatasource(String id) {
        if (useDb()) {
            dbStore.deleteMeta(TABLE_DATASOURCE, id);
            dbStore.deleteDatasetsBySource(id);
            return;
        }
        delete(DATASOURCE_FILE, id);
        List<Map<String, Object>> datasets = listDatasets();
        List<Map<String, Object>> keep = new ArrayList<Map<String, Object>>();
        for (Map<String, Object> ds : datasets) {
            if (!id.equals(String.valueOf(ds.get("datasourceId")))) keep.add(ds);
        }
        write(DATASET_FILE, keep);
    }

    /** 删除数据集 */
    public void deleteDataset(String id) {
        if (useDb()) { dbStore.deleteMeta(TABLE_DATASET, id); return; }
        delete(DATASET_FILE, id);
    }

    /** 字典配置。表还没建时回退到 weixuan-meta/dicts.json，避免档案预览不可用。 */
    public List<Map<String, Object>> listDicts() {
        List<Map<String, Object>> list = dictTableAvailable() ? dbStore.listMeta(TABLE_DICT) : read(DICT_FILE);
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        if (list != null) {
            for (Map<String, Object> item : list) {
                if (item != null) out.add(item);
            }
        }
        return out;
    }

    /** 保存一条字典配置。编码由页面传入，不限于预置的三本。 */
    public Map<String, Object> saveDict(Map<String, Object> item) {
        if (item.get("id") == null || String.valueOf(item.get("id")).trim().length() == 0) {
            throw new IllegalArgumentException("字典编码不能为空");
        }
        if (item.get("name") == null || String.valueOf(item.get("name")).trim().length() == 0) {
            item.put("name", item.get("id"));
        }
        if (dictTableAvailable()) {
            dbStore.saveMeta(TABLE_DICT, item);
            return item;
        }
        return save(DICT_FILE, item);
    }

    public void deleteDict(String id) {
        if (id == null || id.trim().length() == 0) {
            throw new IllegalArgumentException("字典编码不能为空");
        }
        if (dictTableAvailable()) {
            dbStore.deleteMeta(TABLE_DICT, id);
            return;
        }
        delete(DICT_FILE, id);
    }

    private boolean dictTableAvailable() {
        if (!useDb()) return false;
        if (dictTableReady) return true;
        try {
            dbStore.listMeta(TABLE_DICT);
            dictTableReady = true;
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    // ==================== 通用 JSON 文件读写 ====================

    @SuppressWarnings("unchecked")
    private Map<String, Object> save(String file, Map<String, Object> item) {
        List<Map<String, Object>> list = read(file);
        String id = item.get("id") == null ? null : String.valueOf(item.get("id"));
        if (id == null || id.trim().length() == 0) {
            id = UUID.randomUUID().toString().replace("-", "");
            item.put("id", id);
            list.add(item);
        } else {
            boolean found = false;
            for (int i = 0; i < list.size(); i++) {
                if (id.equals(String.valueOf(list.get(i).get("id")))) {
                    list.set(i, item);
                    found = true;
                    break;
                }
            }
            if (!found) list.add(item);
        }
        write(file, list);
        return item;
    }

    private void delete(String file, String id) {
        List<Map<String, Object>> list = read(file);
        Iterator<Map<String, Object>> it = list.iterator();
        while (it.hasNext()) {
            if (id.equals(String.valueOf(it.next().get("id")))) it.remove();
        }
        write(file, list);
    }

    private List<Map<String, Object>> read(String fileName) {
        File f = new File(dir(), fileName);
        if (!f.exists()) return new ArrayList<Map<String, Object>>();
        InputStream in = null;
        try {
            in = new FileInputStream(f);
            List<Map<String, Object>> list = mapper.readValue(in, new TypeReference<List<Map<String, Object>>>() { });
            return list == null ? new ArrayList<Map<String, Object>>() : list;
        } catch (Exception e) {
            return new ArrayList<Map<String, Object>>();
        } finally {
            IOUtils.closeQuietly(in);
        }
    }

    private void write(String fileName, List<Map<String, Object>> list) {
        OutputStream out = null;
        try {
            out = new FileOutputStream(new File(dir(), fileName));
            mapper.writerWithDefaultPrettyPrinter().writeValue(out, list);
        } catch (Exception e) {
            throw new RuntimeException("保存元数据失败: " + e.getMessage(), e);
        } finally {
            IOUtils.closeQuietly(out);
        }
    }

    private File dir() {
        File f = new File(META_DIR);
        if (!f.exists()) f.mkdirs();
        return f;
    }
}
