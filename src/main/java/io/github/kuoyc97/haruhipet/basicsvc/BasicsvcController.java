package io.github.kuoyc97.haruhipet.basicsvc;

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
@RequestMapping("/basicsvc")
public class BasicsvcController {

    private final BasicsvcSvc svc;

    public BasicsvcController(BasicsvcSvc svc) {
        this.svc = svc;
    }

    @GetMapping("/create")
    public BasicsvcEntity create() {
        return svc.create();
    }

    @PostMapping("/save")
    public BasicsvcEntity save(@RequestBody @Valid BasicsvcEntity entity) {
        return svc.save(entity);
    }

    @PostMapping("/status")
    public BasicsvcEntity changeStatus(@RequestBody @Valid StatusRequest<ActiveStatus> request) {
        return svc.changeStatus(request);
    }

    @GetMapping("/{pk}")
    public BasicsvcEntity get(@PathVariable String pk) {
        return svc.get(pk);
    }
}
