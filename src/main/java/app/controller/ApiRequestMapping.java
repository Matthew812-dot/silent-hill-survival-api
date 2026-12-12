package app.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.util.EnumSet;
import org.springframework.boot.webmvc.autoconfigure.WebMvcRegistrations;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.pattern.PathPattern;

@Component
class ApiRequestMapping implements WebMvcRegistrations {
    @Override
    public RequestMappingHandlerMapping getRequestMappingHandlerMapping() {
        return new ExplicitMethodMapping();
    }

    private static class ExplicitMethodMapping extends RequestMappingHandlerMapping {
        @Override
        protected HandlerMethod lookupHandlerMethod(String path, HttpServletRequest request) throws Exception {
            String method = request.getMethod();
            if (HttpMethod.HEAD.matches(method) || HttpMethod.OPTIONS.matches(method)) {
                var allowed = EnumSet.noneOf(RequestMethod.class);
                PathPattern best = null;
                for (var mapping : getHandlerMethods().keySet()) {
                    var match = mapping.getPathPatternsCondition().getMatchingCondition(request);
                    if (match == null) {
                        continue;
                    }
                    var pattern = match.getFirstPattern();
                    int order = PathPattern.SPECIFICITY_COMPARATOR.compare(pattern, best);
                    if (order < 0) {
                        best = pattern;
                        allowed.clear();
                    }
                    if (order <= 0) {
                        allowed.addAll(mapping.getMethodsCondition().getMethods());
                    }
                }
                if (!allowed.isEmpty() && !allowed.contains(RequestMethod.valueOf(method))) {
                    throw new HttpRequestMethodNotSupportedException(method,
                            allowed.stream().map(RequestMethod::name).toList());
                }
            }
            return super.lookupHandlerMethod(path, request);
        }
    }
}
