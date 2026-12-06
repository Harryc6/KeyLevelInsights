package com.kli.backend.characters;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class CharacterUpdateService {

    private final CharacterSpecRepository specRepository;

    public CharacterUpdateService(CharacterSpecRepository specRepository) {
        this.specRepository = specRepository;
    }

    @Transactional
    public RatingUpdateResults updateCharacterSpecs(List<Long> characterId, List<Integer> periodIds) {
        List<CharacterSpecScoreRow> rows = specRepository.findSeasonScoresForCharacters(characterId, periodIds);
        int updates = 0;
        BigDecimal ratingChange = BigDecimal.ZERO;
        for (CharacterSpecScoreRow row : rows) {
            BigDecimal delta = row.calculatedRating().subtract(row.previousRating());
            if (delta.signum() == 0) continue;
            specRepository.getReferenceById(row.characterSpecId()).setRating(row.calculatedRating());
            updates++;
            ratingChange = ratingChange.add(delta);
        }
        return new RatingUpdateResults(updates, ratingChange);
    }

}
