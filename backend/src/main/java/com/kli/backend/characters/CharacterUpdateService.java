package com.kli.backend.characters;

import com.kli.backend.runs.DungeonRating;
import com.kli.backend.runs.RunParticipantRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    public void updateCharacterRating(long characterId, List<Integer> periodIds) {
        for (CharacterSpec spec : specRepository.getByCharacterId(characterId)) {
            double rating = participantRepository.findDungeonBests(spec.getId(), periodIds).stream()
                    .mapToDouble(DungeonRating::rating).sum();
            spec.setRating(rating);
        }
    }

}
