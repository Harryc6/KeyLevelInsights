package com.kli.backend.representation;

import com.kli.backend.blizzard.enums.SpecRole;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Representation")
@RequestMapping("/api/representation")
public class RepresentationController {

    private final RepresentationService service;

    public RepresentationController(RepresentationService service) {
        this.service = service;
    }

    @GetMapping
    public PeriodSpecFrequency getSpecFrequency(@RequestParam("period") int period,
                                                @RequestParam(value = "dungeon", required = false) Integer dungeon,
                                                @RequestParam(value = "role", required = false) SpecRole role) {
        return service.getSpecFrequencyByPeriodDungeonAndRole(period, dungeon, role);
    }

    @GetMapping("/compositions")
    public CompositionReport getCompositions(@RequestParam("period") int period,
                                             @RequestParam("keyLevel") int keyLevel,
                                             @RequestParam(value = "dungeon", required = false) Integer dungeon) {
        return service.getCompositions(period, keyLevel, dungeon);
    }

}
