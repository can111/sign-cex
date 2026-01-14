package com.xbank.cex.signatureservice.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Iterator;
import java.util.SortedMap;
import java.util.TreeMap;

public final class JsonCanonicalizer { // Deprecated: kept for backward compatibility; use JsonSorterUtil
    private static final ObjectMapper mapper = new ObjectMapper()
            .disable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS);

    private JsonCanonicalizer() {}

    public static String canonicalize(Object payload) {
        JsonNode node = mapper.valueToTree(payload);
        JsonNode sorted = sortObjectKeys(node);
        try {
            return mapper.writeValueAsString(sorted);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to canonicalize JSON payload", e);
        }
    }

    private static JsonNode sortObjectKeys(JsonNode node) {
        if (node.isObject()) {
            ObjectNode obj = (ObjectNode) node;
            SortedMap<String, JsonNode> sorted = new TreeMap<>();
            Iterator<String> it = obj.fieldNames();
            while (it.hasNext()) {
                String field = it.next();
                sorted.put(field, sortObjectKeys(obj.get(field)));
            }
            ObjectNode out = mapper.createObjectNode();
            for (var entry : sorted.entrySet()) {
                out.set(entry.getKey(), entry.getValue());
            }
            return out;
        } else if (node.isArray()) {
            // Keep array order, but sort any nested objects inside recursively
            for (int i = 0; i < node.size(); i++) {
                ((ObjectNode) mapper.createObjectNode()).set("tmp", node.get(i));
            }
            // Rebuild array with recursively processed children
            var arr = mapper.createArrayNode();
            node.forEach(child -> arr.add(sortObjectKeys(child)));
            return arr;
        } else {
            return node;
        }
    }
}


