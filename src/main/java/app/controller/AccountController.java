package app.controller;

import app.service.AccountService;
import app.service.SurvivalService;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@RestController
public class AccountController {
    private final AccountService accounts;
    private final JsonMapper mapper;
    private final SurvivalService survival;

    public AccountController(AccountService accounts, JsonMapper mapper, SurvivalService survival) {
        this.survival = survival;
        this.accounts = accounts;
        this.mapper = mapper;
    }

    @PostMapping(value = "/register", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    void register(InputStream input) throws IOException {
        var body = RequestBody.readJson(input, mapper);
        if (body == null || !body.isObject() || body.size() != 2
                || !body.path("login").isString() || !body.path("password").isString()) {
            throw new BadRequestException("Expected login and password");
        }
        switch (accounts.register(body.get("login").asString(), body.get("password").asString())) {
            case INVALID -> throw new BadRequestException("Invalid login or password");
            case TAKEN -> throw new ResponseStatusException(HttpStatus.CONFLICT, "Login already taken");
            case CREATED -> {}
        }
    }

    @DeleteMapping("/admin/items/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void moderateItem(@PathVariable String id, HttpServletRequest request) {
        if (!survival.deleteForModeration(RequestParameters.adminItemId(id, request))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Item not found");
        }
    }

    @GetMapping("/admin/accounts")
    List<String> accounts() {
        return accounts.listLogins();
    }
}
