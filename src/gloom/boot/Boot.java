package gloom.boot;

import fr.eloane.kit.data.DataDirs;
import fr.eloane.kit.data.DiskScanner;
import fr.eloane.kit.data.DiskSet;
import fr.eloane.kit.data.PortConfig;
import fr.eloane.kit.data.Progress;
import fr.eloane.kit.data.ScanResult;
import gloom.Assets;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * Les disquettes de Gloom Deluxe, par la bibliothèque commune des portages (amiga-port-kit).
 *
 * C'est le kit qui les trouve, les reconnaît (volumes {@code gloomprog} / {@code gloomdata}, cf.
 * {@code config_adf.json}), les importe ou propose de les télécharger depuis Amiga Museum (Gloom
 * Deluxe est un freeware depuis 2013) et les lit (OFS/FFS). Côté jeu il ne reste que le
 * branchement : {@link #use} passe le {@link DiskSet} à {@link Assets}.
 *
 * <ul>
 *   <li>desktop : {@code gloom.host.DesktopBoot} (lanceur Swing du kit : logo, import,
 *       téléchargement) ;</li>
 *   <li>Android : {@code PortLauncherActivity} du kit, puis {@code PortDisks.get(context)} ;</li>
 *   <li>harnais / sans écran : {@link #scan()}, sans rien demander.</li>
 * </ul>
 */
public final class Boot {

    /** Ancien dossier des disquettes (versions ≤ 0.8 du portage), encore examiné. */
    private static final Path LEGACY = Paths.get(System.getProperty("user.home"), ".gloom-java", "adf");

    private Boot() {
    }

    /** {@code config_adf.json} (ressource du classpath, ou fichier du dossier courant). */
    public static PortConfig config() {
        try {
            return PortConfig.locate(Boot.class.getClassLoader());
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException(e.getMessage(), e);
        }
    }

    /**
     * Dossiers du desktop : ceux du kit ({@code -Dport.adf.dir}, {@code ~/.amiga-ports/gloom/adf},
     * {@code ./adf}, {@code ../adf}), puis {@code -Dgloom.adf}, {@code <appli>/adf} (paquet natif,
     * {@code -Dgloom.appdir}) et l'ancien {@code ~/.gloom-java/adf}.
     */
    public static DataDirs desktopDirs(PortConfig config) {
        DataDirs kit = DataDirs.desktop(config);
        List<Path> search = new ArrayList<>(kit.search());
        String prop = System.getProperty("gloom.adf");
        if (prop != null) addOnce(search, Paths.get(prop));
        String app = System.getProperty("gloom.appdir");
        if (app != null) addOnce(search, Paths.get(app, "adf"));
        addOnce(search, LEGACY);
        return new DataDirs(kit.storage(), search);
    }

    /** Branche les disquettes sur la couche d'assets du moteur. */
    public static void use(DiskSet disks) {
        Assets.useDisks(disks);
    }

    /** Sans écran (harnais) : les disquettes si elles sont toutes là, sinon null. Rien n'est demandé. */
    public static DiskSet scan() {
        PortConfig config = config();
        ScanResult r = new DiskScanner(config, desktopDirs(config)).scan(Progress.NONE);
        return r.complete() ? r.disks() : null;
    }

    /** {@code gradle checkDisks} : monte les disquettes et dit lesquelles, sans fenêtre. */
    public static void main(String[] args) {
        DiskSet d = scan();
        if (d == null) {
            System.err.println("[disquettes] introuvables dans " + desktopDirs(config()).search());
            System.exit(1);
        }
        use(d);
        System.out.println("[disquettes] montees : " + Assets.describe());
    }

    private static void addOnce(List<Path> list, Path p) {
        Path abs = p.toAbsolutePath().normalize();
        if (!list.contains(abs)) list.add(abs);
    }
}
