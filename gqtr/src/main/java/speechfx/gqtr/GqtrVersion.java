package speechfx.gqtr;

import jarrunner.jr.apputils.JrApp;
import picocli.CommandLine.IVersionProvider;

import java.util.Optional;

final class GqtrVersion implements IVersionProvider {
    @Override
    public String[] getVersion() {
        var version = JrApp.appVersion()
                .or(() -> Optional.ofNullable(Gqtr.class.getPackage().getImplementationVersion()))
                .orElse("(development build)");
        return new String[]{"gqtr " + version};
    }
}
