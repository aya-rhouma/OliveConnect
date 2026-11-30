package isims.oliveconnect.controller;

import isims.oliveconnect.dto.AgricultureStatisticDto;
import isims.oliveconnect.service.AgricultureStatisticQueryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Consultation des statistiques agricoles importées (écran « Référentiels et statistiques », T54). */
@RestController
@RequestMapping("/api/agriculture-statistics")
public class AgricultureStatisticController {

    private final AgricultureStatisticQueryService service;

    public AgricultureStatisticController(AgricultureStatisticQueryService service) {
        this.service = service;
    }

    /** Filtres facultatifs : indicator, territory, fromYear, toYear. Triée par année croissante. */
    @GetMapping
    public List<AgricultureStatisticDto> search(@RequestParam(name = "indicator", required = false) String indicator,
                                                @RequestParam(name = "territory", required = false) String territory,
                                                @RequestParam(name = "fromYear", required = false) Integer fromYear,
                                                @RequestParam(name = "toYear", required = false) Integer toYear) {
        return service.search(indicator, territory, fromYear, toYear);
    }

    /** Indicateurs et territoires disponibles : {"indicators": [...], "territories": [...]}. */
    @GetMapping("/filters")
    public Map<String, List<String>> filters() {
        return service.filters();
    }
}
