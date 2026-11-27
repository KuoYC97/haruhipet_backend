package io.github.kuoyc97.haruhipet.pet;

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
@RequestMapping("/pet")
public class PetController {
    private final PetSvc svc;

    public PetController(PetSvc svc) {
        this.svc = svc;
    }

    @GetMapping("/{pk}")
    public PetEntity get(@PathVariable String pk) {
        return svc.get(pk);
    }

    @GetMapping("/create")
    public PetEntity create() {
        return svc.createEntity();
    }

    @PostMapping("/save")
    public PetEntity save(@RequestBody @Valid PetEntity entity) {
        return svc.save(entity);
    }

    @PostMapping("/quickcreate")
    public PetEntity quickCreate(@RequestBody @Valid PetQuickCreateRequest request) {
        return svc.quickCreate(request);
    }

    @PostMapping("/status")
    public PetEntity changeStatus(@RequestBody @Valid StatusRequest<ActiveStatus> request) {
        return svc.changeStatus(request);
    }
}
