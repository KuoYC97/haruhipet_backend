package io.github.kuoyc97.haruhipet.menu;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/menu")
public class MenuController {

    private final MenuSvc svc;

    public MenuController(MenuSvc svc) {
        this.svc = svc;
    }

    @GetMapping("/create")
    public MenuEntity create() {
        return svc.create();
    }

    @PostMapping("/save")
    public MenuEntity save(@RequestBody @Valid MenuEntity entity) {
        return svc.save(entity);
    }

    @GetMapping("/{pk}")
    public MenuEntity get(@PathVariable String pk) {
        return svc.get(pk);
    }

    @PostMapping("/delete")
    public String delete(@RequestBody String pk) {
        svc.delete(pk);
        return "delete success";
    }
}
