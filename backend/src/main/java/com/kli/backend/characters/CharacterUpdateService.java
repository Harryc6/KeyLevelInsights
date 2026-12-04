package com.kli.backend.characters;

import com.kli.backend.runs.DungeonRating;
import com.kli.backend.runs.RunParticipantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class CharacterUpdateService {

    private final CharacterSpecRepository specRepository;
    private final RunParticipantRepository participantRepository;

    public CharacterUpdateService(CharacterSpecRepository specRepository, RunParticipantRepository participantRepository) {
        this.specRepository = specRepository;
        this.participantRepository = participantRepository;
    }

    @Transactional
    public List<Double> updateCharacterRating(long characterId, List<Integer> periodIds) {
        List<Double> ratingChange = new ArrayList<>();
        for (CharacterSpec spec : specRepository.getByCharacterId(characterId)) {
            double rating = participantRepository.findDungeonBests(spec.getId(), periodIds).stream()
                    .mapToDouble(DungeonRating::rating).sum();
            double delta = rating - spec.getRating();
            if (delta != 0) {
                ratingChange.add(delta);
                spec.setRating(rating);
            }
        }
        return ratingChange;
    }

}
