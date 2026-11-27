package io.github.kuoyc97.haruhipet.svcorder;

import io.github.kuoyc97.haruhipet.core.StatusRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/svcorder")
public class SvcorderController {

    private final SvcorderSvc svc;
    private final SuggestPriceSvc suggestPriceSvc;

    public SvcorderController(SvcorderSvc svc, SuggestPriceSvc suggestPriceSvc) {
        this.svc = svc;
        this.suggestPriceSvc = suggestPriceSvc;
    }

    @GetMapping("/create")
    public SvcorderEntity create(@RequestParam(required = false) String petUid) {
        return svc.create(petUid);
    }

    @GetMapping("/suggestprice")
    public SuggestPrice suggestPrice(
            @RequestParam String petUid,
            @RequestParam String itemType,
            @RequestParam String svcUid) {
        return suggestPriceSvc.suggest(petUid, itemType, svcUid);
    }

    @GetMapping("/{pk}")
    public SvcorderEntity get(@PathVariable String pk) {
        return svc.get(pk);
    }

    @PostMapping("/save")
    public SvcorderEntity save(@RequestBody @Valid SvcorderEntity entity) {
        return svc.save(entity);
    }

    @PostMapping("/fromappointment")
    public SvcorderEntity fromAppointment(@RequestBody @Valid SvcorderVerRequest request) {
        return svc.fromAppointment(request);
    }

    @PostMapping("/notify")
    public SvcorderEntity notifyPickup(@RequestBody @Valid SvcorderVerRequest request) {
        return svc.notifyPickup(request);
    }

    @PostMapping("/checkout")
    public SvcorderEntity checkout(@RequestBody @Valid SvcorderCheckoutRequest request) {
        return svc.checkout(request);
    }

    @PostMapping("/status")
    public SvcorderEntity changeStatus(@RequestBody @Valid StatusRequest<SvcorderStatus> request) {
        return svc.changeStatus(request);
    }
}
