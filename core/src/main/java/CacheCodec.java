import java.io.DataInput;
import java.io.DataOutput;
import java.io.IOException;
import java.util.List;

/** Binary cache of the aptitude matrix: schema, config hash, floats, species keys. */
public final class CacheCodec {
    private CacheCodec() {
    }

    public static void write(DataOutput out, int schema, String hash, int biomes, int species,
                             float[] table, List<String> speciesKeys) throws IOException {
        out.writeInt(schema);
        out.writeUTF(hash);
        out.writeInt(biomes);
        out.writeInt(species);
        for (float v : table) out.writeFloat(v);
        out.writeInt(speciesKeys.size());
        for (String key : speciesKeys) out.writeUTF(key);
    }

    /** Reads the cache; returns null when schema or hash do not match. */
    public static float[] read(DataInput in, int schema, String hash) throws IOException {
        if (in.readInt() != schema) return null;
        if (!hash.equals(in.readUTF())) return null;
        int biomes = in.readInt();
        int species = in.readInt();
        if (biomes <= 0 || species <= 0) return null;
        float[] table = new float[biomes * species * 3];
        for (int i = 0; i < table.length; i++) table[i] = in.readFloat();
        int keys = in.readInt();
        if (keys != species) return null;
        for (int i = 0; i < keys; i++) in.readUTF();
        return table;
    }

    /** Species keys stored in the cache, read after the table. */
    public static java.util.List<String> species(DataInput in, int expected) throws IOException {
        int keys = in.readInt();
        java.util.ArrayList<String> list = new java.util.ArrayList<>(keys);
        for (int i = 0; i < keys; i++) list.add(in.readUTF());
        return list;
    }
}
