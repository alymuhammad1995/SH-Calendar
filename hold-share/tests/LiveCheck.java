import com.aly.hijricalendar.Update;
import java.nio.file.Files;
import java.nio.file.Paths;

/** The app's own update logic, run against the document GitHub actually returns today. */
public final class LiveCheck {
    public static void main(String[] args) throws Exception {
        String document = new String(Files.readAllBytes(Paths.get("/tmp/live.json")), "UTF-8");
        String version = Update.versionIn(document);
        String link = Update.linkIn(document);
        System.out.println("version read: " + version);
        System.out.println("link read:    " + link);
        System.out.println("is it newer than 2.16.5? " + Update.isNewer(version, "2.16.5"));
        System.out.println("is it newer than 2.16.6? " + Update.isNewer(version, "2.16.6"));
        System.out.println("is it newer than 2.15?   " + Update.isNewer(version, "2.15"));
    }
}
