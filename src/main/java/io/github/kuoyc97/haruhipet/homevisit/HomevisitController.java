package io.github.kuoyc97.haruhipet.homevisit;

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
@RequestMapping("/homevisit")
public class HomevisitController {

    private final HomevisitSvc svc;

    public HomevisitController(HomevisitSvc svc) {
        this.svc = svc;
    }

    @GetMapping("/create")
    public HomevisitEntity create() {
        return svc.create();
    }

    @PostMapping("/save")
    public HomevisitEntity save(@RequestBody @Valid HomevisitEntity entity) {
        return svc.save(entity);
    }

    @PostMapping("/status")
    public HomevisitEntity changeStatus(@RequestBody @Valid StatusRequest<ActiveStatus> request) {
        return svc.changeStatus(request);
    }

    @GetMapping("/{pk}")
    public HomevisitEntity get(@PathVariable String pk) {
        return svc.get(pk);
    }
}
