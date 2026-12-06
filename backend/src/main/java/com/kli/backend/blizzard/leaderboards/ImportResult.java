package com.kli.backend.blizzard.leaderboards;

public record ImportResult(int runsAdded, int charactersAdded, int characterSpecsAdded, int unavailableBoards) {

    public static final ImportResult NONE = new ImportResult(0, 0, 0, 0);

    static final ImportResult UNAVAILABLE_BOARD = new ImportResult(0, 0, 0, 1);

    public ImportResult add(ImportResult result) {
        int runs = runsAdded + result.runsAdded();
        int chars = charactersAdded + result.charactersAdded();
        int specs = characterSpecsAdded + result.characterSpecsAdded();

        return new ImportResult(runs, chars, specs, unavailableBoards + result.unavailableBoards());
    }

}
