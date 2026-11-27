package io.github.kuoyc97.haruhipet.member;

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
@RequestMapping("/member")
public class MemberController {
    private final MemberSvc svc;

    public MemberController(MemberSvc svc) {
        this.svc = svc;
    }

    @GetMapping("/{pk}")
    public MemberEntity get(@PathVariable String pk) {
        return svc.get(pk);
    }

    @GetMapping("/create")
    public MemberEntity create() {
        return svc.createEntity();
    }

    @PostMapping("/save")
    public MemberEntity save(@RequestBody @Valid MemberEntity entity) {
        return svc.save(entity);
    }

    @PostMapping("/status")
    public MemberEntity changeStatus(@RequestBody @Valid StatusRequest<ActiveStatus> request) {
        return svc.changeStatus(request);
    }
}
