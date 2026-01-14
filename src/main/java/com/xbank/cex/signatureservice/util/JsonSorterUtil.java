package com.xbank.cex.signatureservice.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;

@Component
public class JsonSorterUtil {
    private final ObjectMapper objectMapper;

    public JsonSorterUtil(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String sortJsonKeys(Object payload) {
        try {
            JsonNode root = objectMapper.valueToTree(payload);

            if (root == null || root.isNull()) {
                throw new IllegalArgumentException("Payload must not be null");
            }

            if (root.isObject()) {
                ObjectNode sorted = sortObjectNode((ObjectNode) root);
                return objectMapper.writeValueAsString(sorted);
            }

            if (root.isArray()) {
                ArrayNode sorted = sortArrayNode((ArrayNode) root);
                return objectMapper.writeValueAsString(sorted);
            }

            // Scalars / text are not supported for /sign/payload; guide clients to /sign/string
            throw new IllegalArgumentException("Invalid payload type for /sign/payload. Provide a JSON object or array; use /sign/string for plain text.");
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Failed to process JSON payload", e);
        }
    }

    private ObjectNode sortObjectNode(ObjectNode objectNode) {
        Map<String, JsonNode> sortedMap = new TreeMap<>(Comparator.naturalOrder());
        Iterator<Map.Entry<String, JsonNode>> fields = objectNode.fields();
        while (fields.hasNext()) {
            Map.Entry<String, JsonNode> entry = fields.next();
            JsonNode value = entry.getValue();
            JsonNode nextValue;
            if (value.isObject()) {
                nextValue = sortObjectNode((ObjectNode) value);
            } else if (value.isArray()) {
                nextValue = sortArrayNode((ArrayNode) value);
            } else {
                nextValue = value;
            }
            sortedMap.put(entry.getKey(), nextValue);
        }
        ObjectNode sortedNode = objectMapper.createObjectNode();
        sortedMap.forEach(sortedNode::set);
        return sortedNode;
    }

    private ArrayNode sortArrayNode(ArrayNode arrayNode) {
        ArrayNode sortedArray = objectMapper.createArrayNode();
        for (JsonNode element : arrayNode) {
            if (element.isObject()) {
                sortedArray.add(sortObjectNode((ObjectNode) element));
            } else if (element.isArray()) {
                sortedArray.add(sortArrayNode((ArrayNode) element));
            } else {
                sortedArray.add(element);
            }
        }
        return sortedArray;
    }
}


