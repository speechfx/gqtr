package speechfx.gqtr;

import module java.base;
import jarrunner.jr.apputils.Install;
import jarrunner.jr.apputils.JrApp;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "install", mixinStandardHelpOptions = true, description = "Install this gqtr.exe for this user.",
        footer = {
            "",
            "Copies the exe to %%LOCALAPPDATA%%\\Programs\\gqtr and puts that folder first on your user PATH",
            "(a new terminal sees it). No administrator rights. Running it again repairs the install."
        })
final class InstallCmd implements Callable<Integer> {

    @Option(names = "--no-path", description = "Do not touch the user PATH.")
    boolean noPath;

    @Option(names = "--dir", paramLabel = "<folder>", description = "Install into this folder instead.")
    Path dir;

    @Override
    public Integer call() {
        if (JrApp.exe().isEmpty()) {
            System.err.println("gqtr: install runs from gqtr.exe, not from a jar. Download it: "
                    + "https://github.com/speechfx/gqtr/releases/latest/download/gqtr.exe");
            return 1;
        }
        var install = Install.app("gqtr").description("Transcribe and translate media files with Groq")
                .menuShortcut(false).onPath(!noPath);
        var result = (dir == null ? install : install.installDir(dir.toAbsolutePath())).run();
        if (!result.ok()) return 1;
        System.out.println("gqtr is installed in " + result.command().getParent()
                + (noPath ? "" : ". Open a new terminal to use it. It needs ffmpeg and ffprobe on PATH."));
        return 0;
    }
}
