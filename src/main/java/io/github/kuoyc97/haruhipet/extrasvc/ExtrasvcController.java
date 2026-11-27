package io.github.kuoyc97.haruhipet.extrasvc;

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
@RequestMapping("/extrasvc")
public class ExtrasvcController {

    private final ExtrasvcSvc svc;

    public ExtrasvcController(ExtrasvcSvc svc) {
        this.svc = svc;
    }

    @GetMapping("/create")
    public ExtrasvcEntity create() {
        return svc.create();
    }

    @PostMapping("/save")
    public ExtrasvcEntity save(@RequestBody @Valid ExtrasvcEntity entity) {
        return svc.save(entity);
    }

    @PostMapping("/status")
    public ExtrasvcEntity changeStatus(@RequestBody @Valid StatusRequest<ActiveStatus> request) {
        return svc.changeStatus(request);
    }

    @GetMapping("/{pk}")
    public ExtrasvcEntity get(@PathVariable String pk) {
        return svc.get(pk);
    }
}
