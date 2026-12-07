package com.weixuan.reports.archive;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.Collator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import org.codehaus.jackson.map.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.weixuan.reports.build.ReportDictionary;
import com.weixuan.reports.definition.dataset.Field;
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
    private static final int BROWSE_ROW_LIMIT = 2000;
    private static final int BROWSE_PICK_LIMIT = 300;
    private static final String[] CODE_COLUMNS = {
            "dict_value", "dictValue", "item_value", "item_code", "code", "value", "dict_code", "dictCode"
    };
    private static final String[] LABEL_COLUMNS = {
            "dict_label", "dictLabel", "dict_name", "dictName", "item_name", "label", "name", "text", "title"
    };
    private static final String[] FILTER_COLUMNS = {
            "dict_type", "dictType", "type_code", "typeCode"
    };
    private static final String[] PARENT_COLUMNS = { "parent_id", "parentId", "pid" };
    private static final String[] ID_COLUMNS = { "dict_id", "dictId", "id", "id_" };
    private static final String[] NODE_COLUMNS = { "node_type", "nodeType" };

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
     * 关联弹窗用。不传表名时只返回表名；传了表名再返回列，以及这张表里可以选的数据。
     * 同一张表可以被多本字典关联，用选中的数据区分。
     */
    public Map<String, Object> browse(Map<String, Object> config) {
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        if (config == null) {
            config = new LinkedHashMap<String, Object>();
        }
        String table = blankToNull(str(config.get("table")));
        if (table == null) {
            table = blankToNull(str(config.get("valueTable")));
        }
        if (table == null) {
            body.put("tables", listTables(config));
            return body;
        }
        table = identifier(table, "表名");
        List<String> columns = listColumns(config, table);
        body.put("table", table);
        body.put("columns", columns);
        boolean filterSet = truth(config.get("filterSet"));
        String codeColumn = guessColumn(columns, str(config.get("codeColumn")), CODE_COLUMNS);
        String labelColumn = guessColumn(columns, str(config.get("labelColumn")), LABEL_COLUMNS);
        if (codeColumn != null && codeColumn.equalsIgnoreCase(labelColumn)) {
            labelColumn = guessColumn(columns, null, LABEL_COLUMNS);
            if (labelColumn == null || labelColumn.equalsIgnoreCase(codeColumn)) {
                for (String column : columns) {
                    if (!column.equalsIgnoreCase(codeColumn)) {
                        labelColumn = column;
                        break;
                    }
                }
            }
        }
        String filterColumn;
        if (filterSet) {
            filterColumn = blankToNull(str(config.get("filterColumn")));
            if (filterColumn != null) {
                filterColumn = findColumn(columns, filterColumn);
            }
        } else {
            String parentColumn = findColumn(columns, PARENT_COLUMNS);
            String idColumn = findColumn(columns, ID_COLUMNS);
            filterColumn = parentColumn != null && idColumn != null
                    ? parentColumn
                    : findColumn(columns, FILTER_COLUMNS);
        }
        if (codeColumn == null && !columns.isEmpty()) {
            codeColumn = columns.get(0);
        }
        if (labelColumn == null || (codeColumn != null && labelColumn.equalsIgnoreCase(codeColumn))) {
            for (String column : columns) {
                if (codeColumn == null || !column.equalsIgnoreCase(codeColumn)) {
                    labelColumn = column;
                    break;
                }
            }
        }
        body.put("codeColumn", codeColumn == null ? "" : codeColumn);
        body.put("labelColumn", labelColumn == null ? "" : labelColumn);
        body.put("filterColumn", filterColumn == null ? "" : filterColumn);

        List<Map<String, Object>> raw = query(config, "SELECT * FROM " + table, null, BROWSE_ROW_LIMIT);
        boolean parentGrouped = filterColumn != null && findColumn(columns, PARENT_COLUMNS) != null
                && filterColumn.equalsIgnoreCase(findColumn(columns, PARENT_COLUMNS))
                && findColumn(columns, ID_COLUMNS) != null;
        List<Map<String, Object>> groups = new ArrayList<Map<String, Object>>();
        if (parentGrouped) {
            groups = treeGroups(raw, findColumn(columns, ID_COLUMNS), filterColumn, findColumn(columns, NODE_COLUMNS));
        } else if (filterColumn != null) {
            groups = columnGroups(raw, filterColumn, labelColumn);
        }
        body.put("groups", groups);
        body.put("grouped", Boolean.valueOf(!groups.isEmpty()));

        List<Map<String, String>> picks = new ArrayList<Map<String, String>>();
        if (codeColumn != null && labelColumn != null) {
            for (Map<String, Object> row : raw) {
                if (picks.size() >= BROWSE_PICK_LIMIT) {
                    break;
                }
                if (parentGrouped && isTypeRow(row, filterColumn, findColumn(columns, NODE_COLUMNS))) {
                    continue;
                }
                String code = codeText(cell(row, codeColumn));
                String label = labelText(cell(row, labelColumn));
                if (code.length() == 0 || label.length() == 0) {
                    continue;
                }
                Map<String, String> pick = new LinkedHashMap<String, String>();
                pick.put("code", code);
                pick.put("label", label);
                picks.add(pick);
            }
        }
        body.put("rows", picks);
        body.put("total", Integer.valueOf(raw.size()));
        body.put("truncated", Boolean.valueOf(raw.size() >= BROWSE_ROW_LIMIT));
        return body;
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
            if (isTypeTableName(str(config.get("valueTable"))) && !truth(config.get("relationSet"))) {
                // 类型表只说明这本字典是哪一个类型，真正的显示值要等右侧关系配置。
                return new LinkedHashMap<String, String>();
            }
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
        String valueTable = identifier(str(config.get("valueTable")), "表名");
        String codeColumn = identifier(str(config.get("codeColumn")), "编码列");
        String labelColumn = identifier(str(config.get("labelColumn")), "名称列");
        String linkKind = str(config.get("linkKind"));
        if ("tree".equalsIgnoreCase(linkKind)) {
            linkKind = "column";
        }
        String sql = "SELECT " + codeColumn + " AS dict_code, " + labelColumn + " AS dict_label FROM " + valueTable;
        Map<String, String> named = new LinkedHashMap<String, String>();
        if ("rows".equalsIgnoreCase(linkKind)) {
            List<String> codes = cleanCodes(config.get("linkCodes"));
            if (codes.isEmpty()) {
                throw new ArchiveDataException("请选择数据");
            }
            StringBuilder where = new StringBuilder(" WHERE CONCAT(").append(codeColumn).append(", '') IN (");
            for (int i = 0; i < codes.size(); i++) {
                if (i > 0) {
                    where.append(", ");
                }
                String key = "c" + i;
                where.append(":").append(key);
                named.put(key, codes.get(i));
            }
            where.append(")");
            sql += where.toString();
        } else if (!"all".equalsIgnoreCase(linkKind)) {
            String valueTypeColumn = blankToNull(str(config.get("valueTypeColumn")));
            String typeCode = blankToNull(str(config.get("typeCode")));
            if (valueTypeColumn != null || typeCode != null || "column".equalsIgnoreCase(linkKind)) {
                valueTypeColumn = identifier(valueTypeColumn, "区分列");
                if (typeCode == null) {
                    throw new ArchiveDataException("请选择数据");
                }
                sql += " WHERE CONCAT(" + valueTypeColumn + ", '') = :typeCode";
                named.put("typeCode", typeCode);
            }
        }
        Map<String, String> labels = new LinkedHashMap<String, String>();
        for (Map<String, String> item : toItems(query(config, sql, named, DICT_QUERY_LIMIT))) {
            labels.put(item.get("code"), item.get("label"));
        }
        return labels;
    }

    private List<Map<String, Object>> query(Map<String, Object> config, String sql, Map<String, String> named) {
        return query(config, sql, named, DICT_QUERY_LIMIT);
    }

    private List<Map<String, Object>> query(Map<String, Object> config, String sql, Map<String, String> named, int limit) {
        ConnectionParam param = connection(config);
        param.setSql(sql);
        param.setParameters(named == null || named.isEmpty() ? null : parametersJson(named));
        try {
            List<Map<String, Object>> rows = datasourceService.queryList(param, limit);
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

    private String parametersJson(Map<String, String> values) {
        try {
            List<Map<String, String>> list = new ArrayList<Map<String, String>>();
            if (values != null) {
                for (Map.Entry<String, String> entry : values.entrySet()) {
                    Map<String, String> param = new LinkedHashMap<String, String>();
                    param.put("name", entry.getKey());
                    param.put("type", "String");
                    param.put("defaultValue", entry.getValue() == null ? "" : entry.getValue());
                    list.add(param);
                }
            }
            return mapper.writeValueAsString(list);
        } catch (Exception e) {
            throw new ArchiveDataException("组装字典查询参数失败：" + e.getMessage(), e);
        }
    }

    private List<Map<String, String>> listTables(Map<String, Object> config) {
        List<Map<String, String>> tables = datasourceService.listUserTables(connection(config));
        if (tables == null) {
            return new ArrayList<Map<String, String>>();
        }
        Collections.sort(tables, new Comparator<Map<String, String>>() {
            @Override
            public int compare(Map<String, String> left, Map<String, String> right) {
                String a = left.get("name") == null ? "" : left.get("name");
                String b = right.get("name") == null ? "" : right.get("name");
                return a.compareToIgnoreCase(b);
            }
        });
        return tables;
    }

    private List<String> listColumns(Map<String, Object> config, String table) {
        ConnectionParam param = connection(config);
        param.setSql("SELECT * FROM " + table + " WHERE 1 = 0");
        List<Field> fields = datasourceService.buildFields(param);
        List<String> columns = new ArrayList<String>();
        if (fields == null) {
            return columns;
        }
        for (Field field : fields) {
            if (field == null || field.getName() == null || field.getName().trim().length() == 0) {
                continue;
            }
            if (!columns.contains(field.getName())) {
                columns.add(field.getName());
            }
        }
        return columns;
    }

    private static String guessColumn(List<String> columns, String preferred, String[] candidates) {
        if (!isBlank(preferred)) {
            String found = findColumn(columns, preferred);
            if (found != null) {
                return found;
            }
        }
        return findColumn(columns, candidates);
    }

    private static String findColumn(List<String> columns, String... names) {
        if (columns == null || names == null) {
            return null;
        }
        for (String name : names) {
            if (isBlank(name)) {
                continue;
            }
            for (String column : columns) {
                if (column != null && column.equalsIgnoreCase(name)) {
                    return column;
                }
            }
        }
        return null;
    }

    private List<Map<String, Object>> treeGroups(List<Map<String, Object>> rows, String idColumn,
                                                 String parentColumn, String nodeTypeColumn) {
        List<Map<String, Object>> groups = new ArrayList<Map<String, Object>>();
        if (rows == null) {
            return groups;
        }
        for (Map<String, Object> type : rows) {
            if (type == null || !isTypeRow(type, parentColumn, nodeTypeColumn)) {
                continue;
            }
            String id = codeText(cell(type, idColumn));
            if (id.length() == 0 || "0".equals(id)) {
                continue;
            }
            String label = firstText(cell(type, "dict_name"), cell(type, "dict_label"), cell(type, "name"), cell(type, "label"));
            String hint = firstText(cell(type, "dict_code"), cell(type, "code"));
            if (label.length() == 0) {
                label = hint;
            }
            if (label.length() == 0) {
                continue;
            }
            int count = 0;
            List<String> samples = new ArrayList<String>();
            for (Map<String, Object> row : rows) {
                if (row == null || !id.equals(codeText(cell(row, parentColumn)))) {
                    continue;
                }
                count++;
                if (samples.size() < 3) {
                    String sample = firstText(cell(row, "dict_name"), cell(row, "dict_label"), cell(row, "name"));
                    if (sample.length() > 0 && !samples.contains(sample)) {
                        samples.add(sample);
                    }
                }
            }
            groups.add(group(id, label, hint, count, samples));
        }
        sortGroups(groups);
        return groups;
    }

    private List<Map<String, Object>> columnGroups(List<Map<String, Object>> rows, String filterColumn, String labelColumn) {
        Map<String, Map<String, Object>> grouped = new LinkedHashMap<String, Map<String, Object>>();
        Map<String, List<String>> samples = new LinkedHashMap<String, List<String>>();
        if (rows != null) {
            for (Map<String, Object> row : rows) {
                if (row == null) {
                    continue;
                }
                String value = codeText(cell(row, filterColumn));
                if (value.length() == 0) {
                    continue;
                }
                Map<String, Object> group = grouped.get(value);
                if (group == null) {
                    group = group(value, value, "", 0, new ArrayList<String>());
                    grouped.put(value, group);
                    samples.put(value, new ArrayList<String>());
                }
                group.put("count", Integer.valueOf(((Integer) group.get("count")).intValue() + 1));
                List<String> sample = samples.get(value);
                if (labelColumn != null && sample.size() < 3) {
                    String text = labelText(cell(row, labelColumn));
                    if (text.length() > 0 && !text.equals(value) && !sample.contains(text)) {
                        sample.add(text);
                    }
                }
            }
        }
        List<Map<String, Object>> groups = new ArrayList<Map<String, Object>>();
        for (Map.Entry<String, Map<String, Object>> entry : grouped.entrySet()) {
            List<String> sample = samples.get(entry.getKey());
            entry.getValue().put("sample", joinSamples(sample));
            if (sample != null && sample.size() == 1 && Integer.valueOf(1).equals(entry.getValue().get("count"))) {
                entry.getValue().put("hint", String.valueOf(entry.getValue().get("value")));
                entry.getValue().put("label", sample.get(0));
            }
            groups.add(entry.getValue());
        }
        sortGroups(groups);
        return groups;
    }

    private static Map<String, Object> group(String value, String label, String hint, int count, List<String> samples) {
        Map<String, Object> group = new LinkedHashMap<String, Object>();
        group.put("value", value);
        group.put("label", label);
        group.put("hint", hint == null ? "" : hint);
        group.put("count", Integer.valueOf(count));
        group.put("sample", joinSamples(samples));
        return group;
    }

    private static void sortGroups(List<Map<String, Object>> groups) {
        final Collator collator = Collator.getInstance(Locale.CHINA);
        Collections.sort(groups, new Comparator<Map<String, Object>>() {
            @Override
            public int compare(Map<String, Object> left, Map<String, Object> right) {
                String a = left.get("label") == null ? "" : String.valueOf(left.get("label"));
                String b = right.get("label") == null ? "" : String.valueOf(right.get("label"));
                return collator.compare(a, b);
            }
        });
    }

    private static String joinSamples(List<String> samples) {
        if (samples == null || samples.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (String sample : samples) {
            if (builder.length() > 0) {
                builder.append("、");
            }
            builder.append(sample);
        }
        return builder.toString();
    }

    private static String firstText(Object... values) {
        if (values == null) {
            return "";
        }
        for (Object value : values) {
            String text = labelText(value);
            if (text.length() > 0) {
                return text;
            }
        }
        return "";
    }

    private static boolean isTypeRow(Map<String, Object> row, String parentColumn, String nodeTypeColumn) {
        String nodeType = nodeTypeColumn == null ? "" : codeText(cell(row, nodeTypeColumn));
        if (nodeType.length() > 0) {
            return "type".equalsIgnoreCase(nodeType)
                    || "dict".equalsIgnoreCase(nodeType)
                    || "category".equalsIgnoreCase(nodeType);
        }
        String parent = codeText(cell(row, parentColumn));
        return parent.length() == 0 || "0".equals(parent);
    }

    private static boolean truth(Object value) {
        return Boolean.TRUE.equals(value) || "true".equalsIgnoreCase(str(value));
    }

    /** 字典类型表，例如 sys_dict_type。里面是字典名称，不是报表上要替换的编码。 */
    private static boolean isTypeTableName(String name) {
        if (isBlank(name)) {
            return false;
        }
        String text = name.trim().toLowerCase();
        int dot = text.lastIndexOf('.');
        if (dot >= 0) {
            text = text.substring(dot + 1);
        }
        return text.endsWith("_type") || text.endsWith("_dict_type") || text.contains("dict_type");
    }

    private static List<String> cleanCodes(Object raw) {
        List<String> codes = new ArrayList<String>();
        if (!(raw instanceof List)) {
            return codes;
        }
        for (Object item : (List<?>) raw) {
            String code = codeText(item);
            if (code.length() == 0 || codes.contains(code)) {
                continue;
            }
            codes.add(code);
        }
        return codes;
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
        String linkKind = blankToEmpty(str(item.get("linkKind")));
        List<String> linkCodes = cleanCodes(item.get("linkCodes"));
        if ("table".equals(source)) {
            identifier(str(item.get("valueTable")), "表名");
            String codeColumn = identifier(str(item.get("codeColumn")), "编码列");
            String labelColumn = identifier(str(item.get("labelColumn")), "名称列");
            if (codeColumn.equalsIgnoreCase(labelColumn)) {
                throw new IllegalArgumentException("编码列和名称列不能是同一列");
            }
            if ("tree".equalsIgnoreCase(linkKind)) {
                linkKind = "column";
            }
            if (isBlank(linkKind)) {
                linkKind = isBlank(str(item.get("typeCode"))) ? "all" : "column";
            }
            if ("rows".equalsIgnoreCase(linkKind)) {
                linkKind = "rows";
                if (linkCodes.isEmpty()) {
                    throw new IllegalArgumentException("请选择数据");
                }
                if (linkCodes.size() > 500) {
                    throw new IllegalArgumentException("一次最多勾选 500 条数据");
                }
            } else if ("all".equalsIgnoreCase(linkKind)) {
                linkKind = "all";
                linkCodes = new ArrayList<String>();
            } else {
                linkKind = "column";
                linkCodes = new ArrayList<String>();
                identifier(str(item.get("valueTypeColumn")), "区分列");
                if (isBlank(str(item.get("typeCode")))) {
                    throw new IllegalArgumentException("请选择数据");
                }
            }
            if (!isBlank(str(item.get("typeTable")))) {
                identifier(str(item.get("typeTable")), "类型表");
                identifier(str(item.get("typeCodeColumn")), "类型编码列");
                if (!isBlank(str(item.get("typeNameColumn")))) {
                    identifier(str(item.get("typeNameColumn")), "类型名称列");
                }
            }
        } else {
            linkKind = "";
            linkCodes = new ArrayList<String>();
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
        boolean columnLink = "table".equals(source) && "column".equals(linkKind);
        clean.put("typeCode", blankToEmpty(str(item.get("typeCode"))));
        clean.put("typeName", blankToEmpty(str(item.get("typeName"))));
        clean.put("relationSet", Boolean.valueOf(truth(item.get("relationSet"))));
        clean.put("valueTable", blankToEmpty(str(item.get("valueTable"))));
        clean.put("valueTypeColumn", columnLink ? blankToEmpty(str(item.get("valueTypeColumn"))) : "");
        clean.put("codeColumn", blankToEmpty(str(item.get("codeColumn"))));
        clean.put("labelColumn", blankToEmpty(str(item.get("labelColumn"))));
        clean.put("linkKind", linkKind);
        clean.put("linkCodes", linkCodes);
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
        if (value instanceof BigInteger) {
            return value.toString();
        }
        if (value instanceof BigDecimal) {
            BigDecimal decimal = ((BigDecimal) value).stripTrailingZeros();
            if (decimal.scale() <= 0) {
                return decimal.toBigInteger().toString();
            }
            return decimal.toPlainString();
        }
        if (value instanceof Number) {
            Number number = (Number) value;
            double decimal = number.doubleValue();
            if (!Double.isNaN(decimal) && !Double.isInfinite(decimal) && decimal == Math.rint(decimal)
                    && decimal >= Long.MIN_VALUE && decimal <= Long.MAX_VALUE) {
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
            map.put("typeName", "");
            map.put("relationSet", Boolean.FALSE);
            map.put("valueTable", "");
            map.put("valueTypeColumn", "");
            map.put("codeColumn", "");
            map.put("labelColumn", "");
            map.put("linkKind", "");
            map.put("linkCodes", new ArrayList<String>());
            return map;
        }
    }
}
