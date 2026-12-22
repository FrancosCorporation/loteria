package br.com.francoscorporation.loteria.engine;

/** Regras imutáveis de uma modalidade. */
public final class Lottery {
    private final String id;
    private final String name;
    private final int minNumber;
    private final int maxNumber;
    private final int drawSize;
    private final int referenceSize;

    public Lottery(String id, String name, int minNumber, int maxNumber,
                   int drawSize, int referenceSize) {
        if (id == null || name == null || minNumber > maxNumber
                || drawSize < 1 || referenceSize < 1
                || drawSize > maxNumber - minNumber + 1
                || referenceSize > maxNumber - minNumber + 1) {
            throw new IllegalArgumentException("Regras de loteria inválidas.");
        }
        this.id = id;
        this.name = name;
        this.minNumber = minNumber;
        this.maxNumber = maxNumber;
        this.drawSize = drawSize;
        this.referenceSize = referenceSize;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public int getMinNumber() { return minNumber; }
    public int getMaxNumber() { return maxNumber; }
    public int getDrawSize() { return drawSize; }
    public int getReferenceSize() { return referenceSize; }
    public int getPopulation() { return maxNumber - minNumber + 1; }
    public String getAssetPath() { return "historicos/" + id + ".txt"; }

    @Override
    public String toString() { return name; }
}
