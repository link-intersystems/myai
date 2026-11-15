package com.linkintersystems.myai.plugins.routing;

import com.linkintersystems.myai.plugin.api.FormData;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class FormRows {

    private static final int MAX_ROWS = 64;

    private final String prefix;
    private final List<String> fields;

    public FormRows(String prefix, List<String> fields) {
        this.prefix = Objects.requireNonNull(prefix, "prefix");
        this.fields = List.copyOf(Objects.requireNonNull(fields, "fields"));
    }

    public List<Map<String, String>> rows(FormData form) {
        List<Map<String, String>> rows = new ArrayList<>();
        for (int index = 0; index < MAX_ROWS; index++) {
            Map<String, String> row = row(form, index);
            boolean deleted = form.first(prefix + index + "-delete").isPresent();
            if (!deleted && row.values().stream().anyMatch(value -> !value.isBlank())) {
                rows.add(row);
            }
        }
        return rows;
    }

    public String field(int index, String field) {
        return prefix + index + "-" + field;
    }

    private Map<String, String> row(FormData form, int index) {
        Map<String, String> row = new LinkedHashMap<>();
        fields.forEach(field -> row.put(field, form.first(field(index, field)).orElse("").strip()));
        return row;
    }
}
