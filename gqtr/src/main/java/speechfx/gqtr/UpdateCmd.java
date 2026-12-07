package speechfx.gqtr;

import module java.base;
import jarrunner.jr.apputils.JrApp;
import jarrunner.jr.apputils.UpdateResult;
import jarrunner.jr.apputils.Updater;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

@Command(name = "update", mixinStandardHelpOptions = true, description = "Move gqtr to the newest release.",
        footer = {"", "--check only says whether a newer release exists: exit 0 current, 10 newer, 1 error."})
final class UpdateCmd implements Callable<Integer> {

    @Option(names = "--check", description = "Only say whether a newer release exists; install nothing.")
    boolean check;

    @Override
    public Integer call() {
        var r = Updater.run(!check, true);
        (r.ok() ? System.out : System.err).println(r.message());
        if (r.updated()) {
            System.out.println("Fetching the new version...");
            JrApp.exe().ifPresent(UpdateCmd::warm);
        }
        return r.status() == UpdateResult.Status.NEWER ? 10 : r.ok() ? 0 : 1;
    }

    /** Fetches the new jar now, rather than at the start of the next transcription. */
    static void warm(Path exe) {
        try {
            new ProcessBuilder(exe.toString(), "--version").redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor();
        } catch (IOException e) {
            System.err.println("gqtr: the new version will be fetched on the next run");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
