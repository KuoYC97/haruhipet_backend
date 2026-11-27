package io.github.kuoyc97.haruhipet.code;

import io.github.kuoyc97.haruhipet.core.ActiveStatus;
import io.github.kuoyc97.haruhipet.core.StatusRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/code")
public class CodeController {

    private final CodeSvc svc;

    public CodeController(CodeSvc svc) {
        this.svc = svc;
    }

    @GetMapping("/create")
    public CodeEntity create() {
        return svc.create();
    }

    @PostMapping("/save")
    public CodeEntity save(@RequestBody @Valid CodeEntity entity) {
        return svc.save(entity);
    }

    @PostMapping("/status")
    public CodeEntity changeStatus(@RequestBody @Valid StatusRequest<ActiveStatus> request) {
        return svc.changeStatus(request);
    }

    @GetMapping("/{pk}")
    public CodeEntity get(@PathVariable String pk) {
        return svc.get(pk);
    }
}
