import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public class FilterProfiles {
    private final Path directory, watchlist;
    public FilterProfiles(Path directory, Path watchlist) { this.directory=directory; this.watchlist=watchlist; }
    private Path profile(String name) throws IOException {
        if (!name.matches("[A-Za-z0-9_-]{1,40}")) throw new IOException("Invalid profile name");
        return directory.resolve(name + ".txt");
    }
    public void save(String name) throws IOException { Files.createDirectories(directory); Files.copy(watchlist, profile(name), StandardCopyOption.REPLACE_EXISTING); }
    public void load(String name) throws IOException { replaceWatchlist(Files.readAllLines(profile(name))); }
    public void replaceWatchlist(java.util.List<String> lines) throws IOException {
        Path absolute=watchlist.toAbsolutePath(); Path temp=Files.createTempFile(absolute.getParent(), "watchlist-", ".tmp");
        try { Files.write(temp,lines); try { Files.move(temp,absolute,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); } catch(java.nio.file.AtomicMoveNotSupportedException e) { Files.move(temp,absolute,StandardCopyOption.REPLACE_EXISTING); } }
        finally { Files.deleteIfExists(temp); }
    }
}
