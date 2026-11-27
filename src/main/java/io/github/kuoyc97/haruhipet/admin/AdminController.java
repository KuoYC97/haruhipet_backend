package io.github.kuoyc97.haruhipet.admin;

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
@RequestMapping("/admin")
public class AdminController {
    private final AdminSvc svc;

    public AdminController(AdminSvc svc) {
        this.svc = svc;
    }

    @GetMapping("/{pk}")
    public AdminEntity getAdmin(@PathVariable String pk) {
        return svc.get(pk);
    }

    @GetMapping("/create")
    public AdminEntity createAdmin() {
        return svc.createEntity();
    }

    @PostMapping("/delete")
    public String postMethodName(@RequestBody String pk) {
        svc.delete(pk);

        return "delete success";
    }

    @PostMapping("/status")
    public AdminEntity changeStatus(@RequestBody @Valid StatusRequest<ActiveStatus> request) {
        return svc.changeStatus(request);
    }

    @PostMapping("/save")
    public AdminEntity saveAdmin(@RequestBody @Valid AdminEntity entity) {
        return svc.save(entity);
    }
}
