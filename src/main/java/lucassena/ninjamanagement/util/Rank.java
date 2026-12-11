package lucassena.ninjamanagement.util;

public enum Rank {
    D,
    C,
    B,
    A,
    S;

    public boolean isGreaterThanOrEqualTo(Rank outro) {
        return this.ordinal() >= outro.ordinal();
    }
}