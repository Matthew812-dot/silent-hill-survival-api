package app.controller;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

final class RequestParameters {
    private RequestParameters() {}

    static int parseId(String value) {
        if (!value.matches("[0-9]+")) {
            throw new BadRequestException("Invalid ID");
        }

        int id;
        try {
            id = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new BadRequestException("Invalid ID", e);
        }
        return requirePositiveId(id);
    }

    static int requirePositiveId(int id) {
        if (id <= 0) {
            throw new BadRequestException("Invalid ID");
        }
        return id;
    }

    static boolean hasValuelessParameter(String rawQuery, String name) {
        return UriComponentsBuilder.newInstance().query(rawQuery).build().getQueryParams().entrySet().stream()
                .anyMatch(entry -> entry.getValue().stream().anyMatch(Objects::isNull)
                        && UriUtils.decode(entry.getKey(), StandardCharsets.UTF_8).equals(name));
    }

    static String singleValue(MultiValueMap<String, String> parameters, String name) {
        List<String> values = parameters.get(name);
        if (values == null) {
            return null;
        }
        if (values.size() != 1) {
            throw new BadRequestException("Expected a single " + name + " filter");
        }
        return values.getFirst();
    }
}
