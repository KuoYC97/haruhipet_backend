package io.github.kuoyc97.haruhipet.appointment;

import io.github.kuoyc97.haruhipet.core.StatusRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/appointment")
public class AppointmentController {

    private final AppointmentRepository repository;
    private final AppointmentSvc svc;

    public AppointmentController(AppointmentRepository repository, AppointmentSvc svc) {
        this.repository = repository;
        this.svc = svc;
    }

    @GetMapping("/create")
    public AppointmentEntity create() {
        return svc.create();
    }

    @GetMapping("/{pk}")
    public AppointmentEntity get(@PathVariable String pk) {
        return svc.get(pk);
    }

    @PostMapping("/save")
    public AppointmentEntity save(@RequestBody @Valid AppointmentEntity entity) {
        return svc.save(entity);
    }

    @PostMapping("/status")
    public AppointmentEntity changeStatus(
            @RequestBody @Valid StatusRequest<AppointmentStatus> request) {
        return svc.changeStatus(request);
    }
}
