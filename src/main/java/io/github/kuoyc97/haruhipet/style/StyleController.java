package io.github.kuoyc97.haruhipet.style;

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
@RequestMapping("/style")
public class StyleController {

    private final StyleSvc svc;

    public StyleController(StyleSvc svc) {
        this.svc = svc;
    }

    @GetMapping("/create")
    public StyleEntity create() {
        return svc.create();
    }

    @PostMapping("/save")
    public StyleEntity save(@RequestBody @Valid StyleEntity entity) {
        return svc.save(entity);
    }

    @PostMapping("/status")
    public StyleEntity changeStatus(@RequestBody @Valid StatusRequest<ActiveStatus> request) {
        return svc.changeStatus(request);
    }

    @GetMapping("/{pk}")
    public StyleEntity get(@PathVariable String pk) {
        return svc.get(pk);
    }
}
