package io.github.kuoyc97.haruhipet.species;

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
@RequestMapping("/species")
public class SpeciesController {

    private final SpeciesSvc svc;

    public SpeciesController(SpeciesSvc svc) {
        this.svc = svc;
    }

    @GetMapping("/create")
    public SpeciesEntity create() {
        return svc.create();
    }

    @PostMapping("/save")
    public SpeciesEntity save(@RequestBody @Valid SpeciesEntity entity) {
        return svc.save(entity);
    }

    @PostMapping("/status")
    public SpeciesEntity changeStatus(@RequestBody @Valid StatusRequest<ActiveStatus> request) {
        return svc.changeStatus(request);
    }

    @GetMapping("/{pk}")
    public SpeciesEntity get(@PathVariable String pk) {
        return svc.get(pk);
    }
}
