package io.github.kuoyc97.haruhipet.login;

import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/login")
public class LoginController {

    private final LoginSvc svc;

    public LoginController(LoginSvc svc) {
        this.svc = svc;
    }

    @PostMapping("")
    public ResponseEntity<Map<String, Object>> login(@RequestBody @Valid LoginDto dto) {
        return svc.login(dto);
    }

    @GetMapping("/api/info")
    public ResponseEntity<?> getLoginInfo() {
        return svc.getLoginInfo();
    }

    @GetMapping("/logout")
    public ResponseEntity<?> logout() {
        return svc.logout();
    }
}
