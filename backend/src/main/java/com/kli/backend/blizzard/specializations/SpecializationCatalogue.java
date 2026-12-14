package com.kli.backend.blizzard.specializations;

import com.kli.backend.blizzard.dto.BlizzardNamedRef;
import com.kli.backend.blizzard.enums.SpecRole;
import com.kli.backend.blizzard.specializations.dto.SpecializationDetails;
import com.kli.backend.blizzard.specializations.dto.SpecializationIndex;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Component
public class SpecializationCatalogue {

    private final SpecializationClient client;

    private volatile List<SpecializationDetails> specs;

    private volatile Map<SpecRole, List<Integer>> idsByRole;

    private static final Logger log = LoggerFactory.getLogger(SpecializationCatalogue.class);

    public SpecializationCatalogue(SpecializationClient client) {
        this.client = client;
    }

    @Bean
    @Order(10)
    @Profile("!test")
    public ApplicationRunner fetchSpecializations() {
        return _ -> {
            try {
                loadCatalogue();
            } catch (RestClientException | OAuth2AuthorizationException e) {
                log.warn("Could not refresh the specialization catalogue. Continuing startup", e);
            }
        };
    }

    public void loadCatalogue() {
        SpecializationIndex index = client.fetchSpecializationIndex();
        Map<SpecRole, List<Integer>> next = new EnumMap<>(SpecRole.class);
        List<SpecializationDetails> specs = new ArrayList<>();
        for (BlizzardNamedRef ref : index.specializations()) {
            SpecializationDetails details = fetchSpecializationDetails(ref);
            if (details == null) continue;
            next.computeIfAbsent(details.role().type(), _ -> new ArrayList<>()).add(details.id());
            specs.add(details);
        }

        if (specs.isEmpty()) {
            log.warn("No specialization details were fetched. Catalogue not updated");
            return;
        }

        next.replaceAll((_, ids) -> List.copyOf(ids));
        idsByRole = Map.copyOf(next);
        this.specs = List.copyOf(specs);
        log.info("Fetched specialization ids by role: {}", this.idsByRole);
    }

    private @Nullable SpecializationDetails fetchSpecializationDetails(BlizzardNamedRef ref) {
        try {
            return client.fetchSpecialization(ref.key().href());
        } catch (HttpClientErrorException.NotFound e) {
            log.warn("Skipping specialization with missing details: id={} name={} uri={}",
                    ref.id(), ref.name(), ref.key().href());
            return null;
        }
    }

    public List<Integer> getSpecIds(SpecRole role) {
        var snapshot = idsByRole;
        if (snapshot == null) throw new IllegalStateException("Specialization catalogue has not been loaded");
        return snapshot.getOrDefault(role, List.of());
    }

    public List<SpecializationDetails> getSpecs() {
        var snapshot = specs;
        if (snapshot == null) throw new IllegalStateException("Specialization catalogue has not been loaded");
        return snapshot;
    }


}
