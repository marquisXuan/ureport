package com.weixuan.reports.archive;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.codehaus.jackson.map.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.weixuan.reports.build.ReportDictionary;
import com.weixuan.reports.service.DatasourceService;
import com.weixuan.reports.service.MetaStoreService;
import com.weixuan.reports.service.dto.ConnectionParam;

/**
 * 字典解析。预置密级、保密期限、保管期限，页面上还可以继续加，例如归档状态。
 *
 * <p>渲染前把编码换成名称。顺序是：外部 {@link ArchiveDictionaryProvider}，
 * 然后是字典配置里指定的类型表和值表，再然后是外部接口，最后才是本地维护的条目。
 * 对不上的值保持原样，已经是中文名称的演示数据不会被改掉。
 * 字段可以单独指定用哪本字典，也可以指定不是字典。
 * 没指定时，仍然是字典编码和字段名相同才替换。</p>
 *
 * @author weixuan
 */
public class ArchiveDictionaryService implements ReportDictionary {

    private static final Logger LOG = LoggerFactory.getLogger(ArchiveDictionaryService.class);

    private static final DictDef[] DEFS = {
            new DictDef("secrecyLevel", "密级", "档案密级。报表中的编码会换成这里配置的名称。"),
            new DictDef("secrecyPeriod", "保密期限", "档案保密期限。报表中的编码会换成这里配置的名称。"),
            new DictDef("retentionPeriod", "保管期限", "档案保管期限。报表中的编码会换成这里配置的名称。")
    };

    private static final String[] CODE_KEYS = {
            "code", "dictCode", "dictValue", "value", "key", "id", "编码", "字典值"
    };
    private static final String[] LABEL_KEYS = {
            "label", "dictLabel", "dictName", "name", "text", "title", "名称", "字典名称", "标签"
    };
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final int DICT_QUERY_LIMIT = 5000;

    private final MetaStoreService metaStore;
    private final DatasourceService datasourceService;
    private final List<ArchiveDictionaryProvider> providers;
    private final ArchiveApiDatasetClient datasetClient;
    private final ObjectMapper mapper = new ObjectMapper();

    public ArchiveDictionaryService(MetaStoreService metaStore,
                                    DatasourceService datasourceService,
                                    List<ArchiveDictionaryProvider> providers) {
        this.metaStore = metaStore;
        this.datasourceService = datasourceService;
        this.providers = providers == null
                ? new ArrayList<ArchiveDictionaryProvider>()
                : providers;
        this.datasetClient = new ArchiveApiDatasetClient(metaStore);
    }

    public boolean hasExternalProvider() {
        return !providers.isEmpty();
    }

    /** 配置页上的字典：三本预置的在前，之后是页面上新增的。 */
    public List<Map<String, Object>> listForEdit() {
        List<Map<String, Object>> stored = metaStore.listDicts();
        List<Map<String, Object>> out = new ArrayList<Map<String, Object>>();
        for (DictDef def : DEFS) {
            out.add(present(def, findStored(stored, def.id)));
        }
        if (stored != null) {
            for (Map<String, Object> item : stored) {
                if (item == null || findDef(str(item.get("id"))) != null) {
                    continue;
                }
                out.add(present(null, item));
            }
        }
        return out;
    }

    public void delete(String id) {
        String code = dictCode(id);
        if (findDef(code) != null) {
            throw new IllegalArgumentException("预置字典不能删除");
        }
        metaStore.deleteDict(code);
    }

    public Map<String, Object> save(Map<String, Object> item) {
        Map<String, Object> clean = sanitize(item);
        metaStore.saveDict(clean);
        String id = str(clean.get("id"));
        for (Map<String, Object> current : listForEdit()) {
            if (id.equals(str(current.get("id")))) {
                return current;
            }
        }
        return clean;
    }

    /**
     * 从类型表列出字典类型，供配置页选择。不落库。
     */
    public List<Map<String, String>> listTypes(Map<String, Object> config) {
        String typeTable = identifier(str(config.get("typeTable")), "类型表");
        String typeCodeColumn = identifier(str(config.get("typeCodeColumn")), "类型编码列");
        String typeNameColumn = blankToNull(str(config.get("typeNameColumn")));
        if (typeNameColumn != null) {
            typeNameColumn = identifier(typeNameColumn, "类型名称列");
        }
        String nameSelect = typeNameColumn == null ? typeCodeColumn : typeNameColumn;
        String sql = "SELECT " + typeCodeColumn + " AS dict_code, " + nameSelect + " AS dict_label FROM " + typeTable;
        return toItems(query(config, sql, null));
    }

    /**
     * 按当前表单读取字典，不落库。本地维护直接返回条目；字典表和外部接口会真正查询。
     */
    public List<Map<String, String>> preview(Map<String, Object> config, Map<String, Object> parameters) {
        Map<String, String> labels = resolve(str(config.get("id")), config, parameters, true);
        List<Map<String, String>> rows = new ArrayList<Map<String, String>>();
        for (Map.Entry<String, String> entry : labels.entrySet()) {
            Map<String, String> row = new LinkedHashMap<String, String>();
            row.put("code", entry.getKey());
            row.put("label", entry.getValue());
            rows.add(row);
        }
        return rows;
    }

    @Override
    public Set<String> codes() {
        Set<String> codes = new LinkedHashSet<String>();
        for (Map<String, Object> item : listForEdit()) {
            String id = str(item.get("id"));
            if (!isBlank(id)) {
                codes.add(id);
            }
        }
        return codes;
    }

    @Override
    public Map<String, String> labels(String dictCode, Map<String, Object> parameters) {
        if (isBlank(dictCode) || "none".equalsIgnoreCase(dictCode.trim())) {
            return new LinkedHashMap<String, String>();
        }
        try {
            return resolve(dictCode.trim(), null, parameters, false);
        } catch (RuntimeException e) {
            LOG.warn("字典 [{}] 加载失败，报表保留原始值：{}", dictCode, e.getMessage());
            return new LinkedHashMap<String, String>();
        }
    }

    /** 把结果行里和字典编码同名的字段从编码换成名称。失败时保留原值，不中断报表。 */
    public void apply(List<Map<String, Object>> rows, Map<String, Object> parameters) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        List<Map<String, Object>> dicts = listForEdit();
        Map<String, Map<String, String>> labels = new LinkedHashMap<String, Map<String, String>>();
        for (Map<String, Object> dict : dicts) {
            String id = str(dict.get("id"));
            try {
                labels.put(id, resolve(id, null, parameters, false));
            } catch (Exception e) {
                LOG.warn("字典 [{}] 加载失败，报表保留原始编码：{}", str(dict.get("name")), e.getMessage());
                labels.put(id, new LinkedHashMap<String, String>());
            }
        }
        for (Map<String, Object> row : rows) {
            if (row == null) {
                continue;
            }
            for (Map<String, Object> dict : dicts) {
                translate(row, str(dict.get("id")), labels.get(str(dict.get("id"))));
            }
        }
    }

    private Map<String, String> resolve(String dictCode, Map<String, Object> override,
                                        Map<String, Object> parameters, boolean failFast) {
        if (override == null) {
            for (ArchiveDictionaryProvider provider : providers) {
                if (provider == null) {
                    continue;
                }
                try {
                    Map<String, String> external = provider.load(dictCode, parameters);
                    if (external != null) {
                        return normalize(external);
                    }
                } catch (Exception e) {
                    if (failFast) {
                        throw new ArchiveDataException("外部字典 [" + dictName(dictCode) + "] 读取失败：" + e.getMessage(), e);
                    }
                    LOG.warn("外部字典 [{}] 读取失败，改用字典配置：{}", dictName(dictCode), e.getMessage());
                }
            }
        }

        Map<String, Object> config = override != null ? override : storedConfig(dictCode);
        if ("table".equalsIgnoreCase(str(config.get("source")))) {
            try {
                return fetchTable(config);
            } catch (RuntimeException e) {
                if (failFast) {
                    throw e;
                }
                LOG.warn("字典 [{}] 的字典表读取失败，改用本地条目：{}", dictName(dictCode), e.getMessage());
            }
        }
        if ("api".equalsIgnoreCase(str(config.get("source")))) {
            try {
                return fetchApi(config, parameters);
            } catch (RuntimeException e) {
                if (failFast) {
                    throw e;
                }
                LOG.warn("字典 [{}] 的外部接口读取失败，改用本地条目：{}", dictName(dictCode), e.getMessage());
            }
        }
        return fromItems(config.get("items"));
    }

    private Map<String, String> fetchTable(Map<String, Object> config) {
        String valueTable = identifier(str(config.get("valueTable")), "值表");
        String codeColumn = identifier(str(config.get("codeColumn")), "编码列");
        String labelColumn = identifier(str(config.get("labelColumn")), "名称列");
        String valueTypeColumn = identifier(str(config.get("valueTypeColumn")), "值表类型列");
        String typeCode = blankToNull(str(config.get("typeCode")));
        if (typeCode == null) {
            throw new ArchiveDataException("请选择或填写字典类型编码");
        }
        String sql = "SELECT " + codeColumn + " AS dict_code, " + labelColumn + " AS dict_label FROM "
                + valueTable + " WHERE " + valueTypeColumn + " = :typeCode";
        Map<String, String> labels = new LinkedHashMap<String, String>();
        for (Map<String, String> item : toItems(query(config, sql, typeCode))) {
            labels.put(item.get("code"), item.get("label"));
        }
        return labels;
    }

    private List<Map<String, Object>> query(Map<String, Object> config, String sql, String typeCode) {
        ConnectionParam param = connection(config);
        param.setSql(sql);
        param.setParameters(typeCode == null ? null : parametersJson(typeCode));
        try {
            List<Map<String, Object>> rows = datasourceService.queryList(param, DICT_QUERY_LIMIT);
            return rows == null ? new ArrayList<Map<String, Object>>() : rows;
        } catch (RuntimeException e) {
            String message = e.getCause() != null && e.getCause().getMessage() != null
                    ? e.getCause().getMessage() : e.getMessage();
            throw new ArchiveDataException("读取字典表失败：" + message, e);
        }
    }

    private ConnectionParam connection(Map<String, Object> config) {
        ConnectionParam param = new ConnectionParam();
        String datasourceId = str(config.get("datasourceId"));
        if (isBlank(datasourceId) || "default".equalsIgnoreCase(datasourceId) || "host".equalsIgnoreCase(datasourceId)) {
            param.setType("jdbc");
            param.setUseDefault(true);
            return param;
        }
        Map<String, Object> datasource = findDatasource(datasourceId);
        if (datasource == null) {
            throw new ArchiveDataException("未找到所选数据源");
        }
        String type = str(datasource.get("type"));
        if ("api".equalsIgnoreCase(type)) {
            throw new ArchiveDataException("字典表需要数据库数据源");
        }
        Object host = datasource.get("host");
        boolean useHost = Boolean.TRUE.equals(host) || "true".equalsIgnoreCase(str(host));
        if (useHost || "host".equalsIgnoreCase(type)) {
            param.setType("buildin");
            param.setUseDefault(true);
            String name = str(datasource.get("name"));
            param.setName(isBlank(name) ? "项目默认数据源" : name);
            return param;
        }
        if ("jdbc".equalsIgnoreCase(type)) {
            param.setType("jdbc");
            param.setDriver(str(datasource.get("driver")));
            param.setUrl(str(datasource.get("url")));
            param.setUsername(str(datasource.get("username")));
            param.setPassword(str(datasource.get("password")));
            return param;
        }
        param.setType("buildin");
        param.setName(str(datasource.get("name")));
        return param;
    }

    private Map<String, Object> findDatasource(String id) {
        List<Map<String, Object>> datasources = metaStore.listDatasources();
        if (datasources == null) {
            return null;
        }
        for (Map<String, Object> item : datasources) {
            if (item != null && id.equals(str(item.get("id")))) {
                return item;
            }
        }
        return null;
    }

    private List<Map<String, String>> toItems(List<Map<String, Object>> rows) {
        List<Map<String, String>> items = new ArrayList<Map<String, String>>();
        if (rows == null) {
            return items;
        }
        for (Map<String, Object> row : rows) {
            if (row == null) {
                continue;
            }
            String code = codeText(cell(row, "dict_code"));
            String label = labelText(cell(row, "dict_label"));
            if (code.length() == 0 || label.length() == 0) {
                continue;
            }
            Map<String, String> item = new LinkedHashMap<String, String>();
            item.put("code", code);
            item.put("label", label);
            items.add(item);
        }
        return items;
    }

    private static Object cell(Map<String, Object> row, String name) {
        if (row.containsKey(name)) {
            return row.get(name);
        }
        for (Map.Entry<String, Object> entry : row.entrySet()) {
            if (entry.getKey() != null && name.equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private String parametersJson(String typeCode) {
        try {
            List<Map<String, String>> list = new ArrayList<Map<String, String>>();
            Map<String, String> param = new LinkedHashMap<String, String>();
            param.put("name", "typeCode");
            param.put("type", "String");
            param.put("defaultValue", typeCode);
            list.add(param);
            return mapper.writeValueAsString(list);
        } catch (Exception e) {
            throw new ArchiveDataException("组装字典查询参数失败：" + e.getMessage(), e);
        }
    }

    /** 表名、列名只允许字母数字下划线，避免把配置拼进 SQL 时被注入。schema.table 也允许。 */
    private static String identifier(String raw, String label) {
        if (isBlank(raw)) {
            throw new ArchiveDataException("请填写" + label);
        }
        String text = raw.trim();
        int dot = text.indexOf('.');
        if (dot >= 0) {
            return identifier(text.substring(0, dot), label) + "." + identifier(text.substring(dot + 1), label);
        }
        if (!IDENTIFIER.matcher(text).matches()) {
            throw new ArchiveDataException(label + "只能包含字母、数字和下划线");
        }
        return text;
    }

    private Map<String, String> fetchApi(Map<String, Object> config, Map<String, Object> parameters) {
        List<Map<String, Object>> rows = datasetClient.execute(buildRequestDataset(config), parameters);
        if (rows == null || rows.isEmpty()) {
            return new LinkedHashMap<String, String>();
        }
        String codeField = blankToNull(str(config.get("codeField")));
        String labelField = blankToNull(str(config.get("labelField")));
        String[] fields = detectFields(rows.get(0), codeField, labelField);
        if (fields[0] == null || fields[1] == null) {
            throw new ArchiveDataException("字典接口返回的数据里认不出编码和名称，请填写编码字段、名称字段。实际字段："
                    + joinKeys(rows.get(0)));
        }
        Map<String, String> labels = new LinkedHashMap<String, String>();
        for (Map<String, Object> row : rows) {
            if (row == null || !row.containsKey(fields[0]) || row.get(fields[0]) == null) {
                continue;
            }
            String code = codeText(row.get(fields[0]));
            String label = labelText(row.get(fields[1]));
            if (code.length() == 0 || label.length() == 0) {
                continue;
            }
            labels.put(code, label);
        }
        return labels;
    }

    private Map<String, Object> buildRequestDataset(Map<String, Object> config) {
        Map<String, Object> dataset = new LinkedHashMap<String, Object>();
        String datasetId = str(config.get("datasetId"));
        if (!isBlank(datasetId)) {
            // 选了数据集后，地址、方法、请求头都以数据集为准，避免表单默认的 GET 把数据集盖掉
            Map<String, Object> found = findDatasetById(datasetId);
            if (found == null) {
                throw new ArchiveDataException("未找到所选的 API 数据集");
            }
            dataset.putAll(found);
            dataset.put("type", "api");
            return dataset;
        }
        dataset.put("type", "api");
        dataset.put("name", dictName(str(config.get("id"))));
        copyIfText(dataset, config, "datasourceId");
        copyIfText(dataset, config, "url");
        copyIfText(dataset, config, "method");
        copyIfText(dataset, config, "contentType");
        copyIfText(dataset, config, "body");
        copyIfText(dataset, config, "jsonPath");
        if (config.get("headers") != null) {
            dataset.put("headers", config.get("headers"));
        }
        if (isBlank(str(dataset.get("url"))) && isBlank(str(dataset.get("datasourceId")))) {
            throw new ArchiveDataException("请填写接口地址，或选择 API 数据源 / 数据集");
        }
        return dataset;
    }

    private Map<String, Object> findDatasetById(String id) {
        List<Map<String, Object>> datasets = metaStore.listDatasets();
        if (datasets == null) {
            return null;
        }
        for (Map<String, Object> item : datasets) {
            if (item != null && id.equals(str(item.get("id")))) {
                return item;
            }
        }
        return null;
    }

    private Map<String, Object> storedConfig(String dictCode) {
        Map<String, Object> saved = findStored(metaStore.listDicts(), dictCode);
        if (saved != null) {
            return saved;
        }
        DictDef def = findDef(dictCode);
        if (def != null) {
            return def.base();
        }
        return emptyBase(dictCode, dictCode);
    }

    private Map<String, Object> present(DictDef preset, Map<String, Object> saved) {
        Map<String, Object> merged = preset != null
                ? preset.base()
                : emptyBase(str(saved.get("id")), str(saved.get("name")));
        if (saved != null) {
            merged.putAll(saved);
        }
        String id = preset != null ? preset.id : dictCode(str(merged.get("id")));
        merged.put("id", id);
        merged.put("builtin", Boolean.valueOf(preset != null));
        if (isBlank(str(merged.get("name")))) {
            merged.put("name", preset != null ? preset.name : id);
        }
        if (isBlank(str(merged.get("description")))) {
            merged.put("description", preset != null
                    ? preset.description
                    : "数据里与这个编码同名的字段，会按这里的条目换成名称。");
        }
        if (!(merged.get("items") instanceof List)) {
            merged.put("items", new ArrayList<Object>());
        }
        if (isBlank(str(merged.get("source")))) {
            merged.put("source", "local");
        }
        return merged;
    }

    private Map<String, Object> sanitize(Map<String, Object> item) {
        if (item == null) {
            throw new IllegalArgumentException("字典配置不能为空");
        }
        String id = dictCode(str(item.get("id")));
        String name = blankToNull(str(item.get("name")));
        if (name == null) {
            throw new IllegalArgumentException("请填写字典名称");
        }
        DictDef def = findDef(id);
        String rawSource = str(item.get("source"));
        String source = "table".equalsIgnoreCase(rawSource) ? "table"
                : ("api".equalsIgnoreCase(rawSource) ? "api" : "local");
        if ("table".equals(source)) {
            identifier(str(item.get("valueTable")), "值表");
            identifier(str(item.get("codeColumn")), "编码列");
            identifier(str(item.get("labelColumn")), "名称列");
            identifier(str(item.get("valueTypeColumn")), "值表类型列");
            if (isBlank(str(item.get("typeCode")))) {
                throw new IllegalArgumentException("请选择或填写字典类型编码");
            }
            if (!isBlank(str(item.get("typeTable")))) {
                identifier(str(item.get("typeTable")), "类型表");
                identifier(str(item.get("typeCodeColumn")), "类型编码列");
                if (!isBlank(str(item.get("typeNameColumn")))) {
                    identifier(str(item.get("typeNameColumn")), "类型名称列");
                }
            }
        }
        if ("api".equals(source)
                && isBlank(str(item.get("datasetId")))
                && isBlank(str(item.get("datasourceId")))
                && isBlank(str(item.get("url")))) {
            throw new IllegalArgumentException("外部接口需要填写地址，或选择 API 数据源 / 数据集");
        }
        Map<String, Object> clean = def != null ? def.base() : emptyBase(id, name);
        clean.put("id", id);
        clean.put("name", name);
        clean.put("source", source);
        clean.put("items", cleanItems(item.get("items")));
        clean.put("datasourceId", blankToEmpty(str(item.get("datasourceId"))));
        clean.put("typeTable", blankToEmpty(str(item.get("typeTable"))));
        clean.put("typeCodeColumn", blankToEmpty(str(item.get("typeCodeColumn"))));
        clean.put("typeNameColumn", blankToEmpty(str(item.get("typeNameColumn"))));
        clean.put("typeCode", blankToEmpty(str(item.get("typeCode"))));
        clean.put("valueTable", blankToEmpty(str(item.get("valueTable"))));
        clean.put("valueTypeColumn", blankToEmpty(str(item.get("valueTypeColumn"))));
        clean.put("codeColumn", blankToEmpty(str(item.get("codeColumn"))));
        clean.put("labelColumn", blankToEmpty(str(item.get("labelColumn"))));
        clean.put("datasetId", blankToEmpty(str(item.get("datasetId"))));
        clean.put("url", blankToEmpty(str(item.get("url"))));
        clean.put("method", blankToEmpty(str(item.get("method"))));
        clean.put("contentType", blankToEmpty(str(item.get("contentType"))));
        clean.put("body", blankToEmpty(str(item.get("body"))));
        clean.put("jsonPath", blankToEmpty(str(item.get("jsonPath"))));
        clean.put("codeField", blankToEmpty(str(item.get("codeField"))));
        clean.put("labelField", blankToEmpty(str(item.get("labelField"))));
        if (item.get("headers") != null) {
            clean.put("headers", item.get("headers"));
        }
        clean.put("updateTime", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        return clean;
    }

    private List<Map<String, String>> cleanItems(Object raw) {
        List<Map<String, String>> items = new ArrayList<Map<String, String>>();
        if (!(raw instanceof List)) {
            return items;
        }
        for (Object item : (List<?>) raw) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<?, ?> map = (Map<?, ?>) item;
            String code = map.get("code") == null ? "" : codeText(map.get("code"));
            String label = labelText(map.get("label"));
            if (code.length() == 0 || label.length() == 0) {
                continue;
            }
            Map<String, String> row = new LinkedHashMap<String, String>();
            row.put("code", code);
            row.put("label", label);
            items.add(row);
        }
        return items;
    }

    private static void translate(Map<String, Object> row, String field, Map<String, String> labels) {
        if (labels == null || labels.isEmpty() || !row.containsKey(field) || row.get(field) == null) {
            return;
        }
        String key = codeText(row.get(field));
        if (key.length() == 0) {
            return;
        }
        String label = labels.get(key);
        if (label == null) {
            label = labels.get(String.valueOf(row.get(field)).trim());
        }
        if (label != null && label.length() > 0) {
            row.put(field, label);
        }
    }

    private static Map<String, String> fromItems(Object raw) {
        Map<String, String> labels = new LinkedHashMap<String, String>();
        if (!(raw instanceof List)) {
            return labels;
        }
        for (Object item : (List<?>) raw) {
            if (!(item instanceof Map)) {
                continue;
            }
            Map<?, ?> map = (Map<?, ?>) item;
            if (map.get("code") == null) {
                continue;
            }
            String code = codeText(map.get("code"));
            String label = labelText(map.get("label"));
            if (code.length() == 0 || label.length() == 0) {
                continue;
            }
            labels.put(code, label);
        }
        return labels;
    }

    private static Map<String, String> normalize(Map<String, String> raw) {
        Map<String, String> labels = new LinkedHashMap<String, String>();
        if (raw == null) {
            return labels;
        }
        for (Map.Entry<String, String> entry : raw.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                continue;
            }
            String code = codeText(entry.getKey());
            String label = labelText(entry.getValue());
            if (code.length() == 0 || label.length() == 0) {
                continue;
            }
            labels.put(code, label);
        }
        return labels;
    }

    private static String[] detectFields(Map<String, Object> row, String codeField, String labelField) {
        String codeKey = presentKey(row, codeField, CODE_KEYS, null);
        String labelKey = presentKey(row, labelField, LABEL_KEYS, codeKey);
        return new String[] { codeKey, labelKey };
    }

    private static String presentKey(Map<String, Object> row, String preferred, String[] candidates, String except) {
        if (!isBlank(preferred) && row.containsKey(preferred) && !preferred.equals(except)) {
            return preferred;
        }
        for (String candidate : candidates) {
            if (candidate.equals(except)) {
                continue;
            }
            if (row.containsKey(candidate) && row.get(candidate) != null
                    && String.valueOf(row.get(candidate)).trim().length() > 0) {
                return candidate;
            }
        }
        return null;
    }

    private static String joinKeys(Map<String, Object> row) {
        StringBuilder builder = new StringBuilder();
        for (String key : row.keySet()) {
            if (builder.length() > 0) {
                builder.append("、");
            }
            builder.append(key);
        }
        return builder.length() == 0 ? "（无）" : builder.toString();
    }

    static String codeText(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Number) {
            Number number = (Number) value;
            double decimal = number.doubleValue();
            if (!Double.isNaN(decimal) && !Double.isInfinite(decimal) && decimal == Math.rint(decimal)) {
                return String.valueOf(number.longValue());
            }
        }
        return String.valueOf(value).trim();
    }

    private static String labelText(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Number) {
            return codeText(value);
        }
        return String.valueOf(value).trim();
    }

    private Map<String, Object> findStored(List<Map<String, Object>> stored, String id) {
        if (stored == null) {
            return null;
        }
        for (Map<String, Object> item : stored) {
            if (item != null && id.equals(str(item.get("id")))) {
                return item;
            }
        }
        return null;
    }

    private static DictDef findDef(String id) {
        if (id == null) {
            return null;
        }
        for (DictDef def : DEFS) {
            if (def.id.equals(id)) {
                return def;
            }
        }
        return null;
    }

    /** 字典编码同时是数据集字段名，所以和字段名用同一套字符。 */
    private static String dictCode(String raw) {
        if (isBlank(raw)) {
            throw new IllegalArgumentException("请填写字典编码");
        }
        String text = raw.trim();
        if (!IDENTIFIER.matcher(text).matches()) {
            throw new IllegalArgumentException("字典编码只能包含字母、数字和下划线，并且以字母开头");
        }
        return text;
    }

    private static Map<String, Object> emptyBase(String id, String name) {
        DictDef blank = new DictDef(id, name == null ? id : name,
                "数据里与这个编码同名的字段，会按这里的条目换成名称。");
        return blank.base();
    }

    private static String dictName(String id) {
        for (DictDef def : DEFS) {
            if (def.id.equals(id)) {
                return def.name;
            }
        }
        return id == null ? "字典" : id;
    }

    private static void copyIfText(Map<String, Object> target, Map<String, Object> source, String key) {
        String value = str(source.get(key));
        if (!isBlank(value)) {
            target.put(key, value);
        }
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static String blankToNull(String value) {
        return isBlank(value) ? null : value.trim();
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().length() == 0;
    }

    private static final class DictDef {
        private final String id;
        private final String name;
        private final String description;

        private DictDef(String id, String name, String description) {
            this.id = id;
            this.name = name;
            this.description = description;
        }

        private Map<String, Object> base() {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            map.put("id", id);
            map.put("name", name);
            map.put("description", description);
            map.put("source", "local");
            map.put("items", new ArrayList<Map<String, String>>());
            map.put("datasetId", "");
            map.put("datasourceId", "");
            map.put("url", "");
            map.put("method", "GET");
            map.put("jsonPath", "");
            map.put("codeField", "");
            map.put("labelField", "");
            map.put("typeTable", "");
            map.put("typeCodeColumn", "");
            map.put("typeNameColumn", "");
            map.put("typeCode", "");
            map.put("valueTable", "");
            map.put("valueTypeColumn", "");
            map.put("codeColumn", "");
            map.put("labelColumn", "");
            return map;
        }
    }
}
