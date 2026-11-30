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
    public PeriodSpecFrequency getSpecFrequencyByPeriod(@RequestParam("period") int period,
                                                        @RequestParam(value = "dungeon", required = false) Integer dungeon,
                                                        @RequestParam(value = "role", required = false) SpecRole role) {

        if (dungeon != null && role!=null) return service.getSpecFrequencyByPeriodDungeonAndRole(period, dungeon, role);
        if (dungeon != null) return service.getSpecFrequencyByPeriodAndDungeon(period, dungeon);
        if (role != null) return service.getSpecFrequencyByPeriodAndRole(period, role);
        return service.getSpecFrequencyByPeriod(period);
    }

}
