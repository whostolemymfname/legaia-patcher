package com.mistfall.legaia;

/** Known US Rim Elm page + palette hashes. Location or draw count alone can match unrelated art. */
final class RimElmPages {
    static final int GROUND=1, BUILDINGS=2, FOLIAGE=4, STONE=8;
    static final int ALL=GROUND|BUILDINGS|FOLIAGE|STONE;
    private RimElmPages() {}

    static int group(String id) {
        switch (id) {
            case "3d1e7070e26f1910fb5c3160d29c6718":
            case "0743215931cb2dfe5e4206fdea12c0bf":
            case "5fa992b1882b30449392e9905bca06a0":
                return GROUND;
            case "77e42c3d6a5afb1c69a59229b2e19b31":
            case "9169414811dd6ccaae9fd4786d13879f":
            case "c4f4eec58f68b1285cd7eca8ee963f47":
            case "bbba59472333d87e206771a6fe4c55b2":
            case "2b79f517120e6310bd3939ef9794ac6d":
            case "826c529e6621ce12d7a585527ca40c19":
            case "c3fcbcc48dfdb5fbacd763ebbf19011e":
            case "46db42a13299c09782cd0678195fa02d":
            case "bb802e5c6b7fc50dfdbc73ae2090f7ec":
                return BUILDINGS;
            case "1decaf031cb88a9be45bce5de8530a4f":
            case "0ce7457f14e24476cd64c9b1a4766c43":
            case "b7be591a5dba3f74c3ec8276932d4eb4":
            case "0b16dc7b47bffbcb3c4cc58da5c1760e":
            case "8f7cbfc5e34471545f36350f9cf4a1b6":
                return FOLIAGE;
            case "f071fd71d5de3bd6ec37683922e8218c":
            case "9d97b2c98204111abb9a8c12c3bbab02":
            case "3cf4fb484559bf1ab42a4e279e762df2":
            case "d1c99b6726fb1380e28af830fefee9b0":
            case "aaefff83e2e5a1e952997db81924cb40":
            case "2a65fade6e3b0a6933b2f16399564419":
            case "261f2e40552260e3fd4278e5568eca19":
                return STONE;
            default: return 0;
        }
    }
}
