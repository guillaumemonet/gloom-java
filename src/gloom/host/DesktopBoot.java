package gloom.host;

import fr.eloane.kit.data.DiskSet;
import fr.eloane.kit.data.PortConfig;
import fr.eloane.kit.launcher.PortLauncher;
import gloom.boot.Boot;

/**
 * Démarrage desktop commun à Gloom (2D) et Gloom Rebirth (3D) : le lanceur du kit (logo du studio
 * pendant la recherche, puis, s'il manque des disquettes, l'écran d'import / de téléchargement),
 * puis branchement des disquettes sur le moteur. Exclu des builds Android (Swing).
 */
public final class DesktopBoot {

    private DesktopBoot() {
    }

    /** Bloque jusqu'à ce que les disquettes soient prêtes ; si le joueur quitte, le programme s'arrête. */
    public static void launch() {
        PortConfig config = Boot.config();
        DiskSet disks = PortLauncher.launch(config,
                PortLauncher.Options.defaults().withDirs(Boot.desktopDirs(config)));
        Boot.use(disks);
    }
}
