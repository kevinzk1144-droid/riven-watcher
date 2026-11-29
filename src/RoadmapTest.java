import java.nio.file.*;
import java.util.*;

public class RoadmapTest {
    private static void check(boolean condition, String label) { if(!condition) throw new AssertionError(label); System.out.println("PASS: "+label); }
    public static void main(String[] args) throws Exception {
        Path dir=Files.createTempDirectory("riven-test-");
        Path seen=dir.resolve("seen.txt");
        check(RivenWatcher.readSeenIds(seen).isEmpty(),"missing seen file");
        RivenWatcher.saveSeenId(seen,"first"); RivenWatcher.saveSeenId(seen,"second");
        Set<String> ids=RivenWatcher.readSeenIds(seen);
        check(ids.size()==2 && ids.contains("first") && ids.contains("second"),"IDs survive reload");
        check(SellerWhitelist.allows(Set.of(),"any"),"empty whitelist allows all");
        check(SellerWhitelist.allows(Set.of("seller"),"SELLER"),"whitelist ignores case");
        check(!SellerWhitelist.allows(Set.of("seller"),"other"),"whitelist blocks others");
        Path historyPath=dir.resolve("history.csv"); MarketHistory history=new MarketHistory(historyPath);
        history.record("a","boar",100);history.record("b","boar",200);history.record("c","boar",300);history.record("c","boar",999);
        check(history.score("boar",100,"d").contains("50.0%"),"price score compares distinct observations");
        check(new MarketHistory(historyPath).score("boar",100,"d").contains("50.0%"),"history survives reload");
        check(history.score("other",100,"d").startsWith("Insufficient"),"sparse history has no score");
        Path exported=dir.resolve("export.csv");history.export(exported);check(Files.readAllLines(exported).size()==4,"CSV export contains header and observations");
        Path watch=dir.resolve("watchlist.txt");Files.writeString(watch,"boar,100,\n");FilterProfiles profiles=new FilterProfiles(dir.resolve("profiles"),watch);
        profiles.save("test");Files.writeString(watch,"dread,200,\n");profiles.load("test");check(Files.readString(watch).startsWith("boar"),"profile restores watchlist");
        try {profiles.save("../unsafe"); throw new AssertionError("unsafe name accepted");} catch(java.io.IOException expected) {System.out.println("PASS: profile path validation");}
        System.out.println("All roadmap tests passed.");
    }
}
