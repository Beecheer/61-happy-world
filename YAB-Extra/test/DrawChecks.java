package checks;

import com.google.gson.Gson;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import me.jfenn.bingo.api.BingoApi;
import net.minecraft.server.MinecraftServer;

/** Compare native YAB draws with and without the companion groups, using identical seeds. */
final class DrawChecks {
    private static final List<List<Integer>> PRESETS = List.of(
        List.of(0,0,0,9,16), List.of(7,8,6,4,0));

    static void run(MinecraftServer server) throws Exception {
        var groups = new Gson().fromJson(Files.readString(Path.of("groups.json")), String[][].class);
        Map<String,Integer> family = new HashMap<>();
        for (int i=0; i<groups.length; i++)
            for (String id : groups[i]) family.put(id,i);
        int n = Integer.getInteger("yabextra.samples",64);
        var cards = BingoApi.getINSTANCE().getCards();
        for (boolean grouped : List.of(true,false)) {
            if (!grouped) {
                var cmd = server.getCommands();
                cmd.performPrefixedCommand(server.createCommandSourceStack(),
                    "bingo options filter -tedious -unobtainable -yab_extra_groups");
                cmd.performPrefixedCommand(server.createCommandSourceStack(),"bingo card reroll");
            }
            var rng = new Random(1432);
            int conflicts=0;
            for (var dist : PRESETS) {
                var options = cards.getActiveCard().getOptions().withItemDistribution(dist);
                int[] histogram = new int[26];
                int total = 0, withBan = 0;
                for (int i=0; i<n; i++) {
                    var entries = cards.generateEntries(rng.nextLong(),options,Set.of());
                    Set<String> seen = new HashSet<>();
                    Set<Integer> used = new HashSet<>();
                    int count=0;
                    int bans=0;
                    for (var entry : entries) {
                        String id=entry.getObjectiveId();
                        seen.add(id);
                        if (id.startsWith("yab_extra:")) count++;
                        if (id.startsWith("yab_extra:no_mine_") && ++bans>1)
                            throw new AssertionError("Duplicate mining ban on mixed card");
                        Integer group = family.get(id);
                        if (group!=null && !used.add(group)) conflicts++;
                    }
                    if (seen.size()!=25) throw new AssertionError("Incomplete card");
                    histogram[count]++;
                    total+=count;
                    withBan+=bans;
                }
                System.out.println("CHECK: grouped="+grouped+" dist="+dist+" n="+n+
                    " total="+total+" withBan="+withBan+" histogram="+Arrays.toString(histogram));
                // Per-tier candidate shares after applying YAB 3.0.0's default filters.
                double reference = dist.get(0)*6.0/102 + dist.get(1)*14.0/435 + dist.get(2)*21.0/266
                        + dist.get(3)*16.0/428 + dist.get(4)*18.0/363;
                if (n>=1000 && grouped && Math.abs(total/(n*reference)-1)>0.15)
                    throw new AssertionError("Mixed draw rate deviates from the per-tier reference");
            }
            if (grouped && conflicts!=0) throw new AssertionError("Duplicate family on mixed card");
            if (!grouped && n>=1000 && conflicts==0) throw new AssertionError("Control still grouped");
        }
        var cmd=server.getCommands();
        cmd.performPrefixedCommand(server.createCommandSourceStack(),
            "bingo options filter +items +yab_extra +yab_extra_groups -tedious -unobtainable");
        cmd.performPrefixedCommand(server.createCommandSourceStack(),"bingo card reroll");
        int extras=0;
        for (int seed=0; seed<128; seed++) {
            Set<Integer> used=new HashSet<>();
            var entries=cards.generateEntries(seed,cards.getActiveCard().getOptions(),Set.of());
            for (var entry:entries) {
                String id=entry.getObjectiveId();
                if (id.startsWith("yab_extra:")) extras++;
                Integer group=family.get(id);
                if (group!=null && !used.add(group)) throw new AssertionError("Explicit groups not applied");
            }
        }
        if (extras==0 || extras==128*25) throw new AssertionError("Expected both pools");
        System.out.println("CHECK: mixed groups passed");
    }
}
