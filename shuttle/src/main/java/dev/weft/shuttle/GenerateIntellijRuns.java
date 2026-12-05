package dev.weft.shuttle;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.TaskAction;
import org.gradle.work.DisableCachingByDefault;

import java.io.IOException;
import java.nio.file.Files;

@DisableCachingByDefault(because = "Writes small, local IntelliJ run configuration files")
public abstract class GenerateIntellijRuns extends DefaultTask {
    @Input public abstract Property<String> getTaskPrefix();
    @OutputFile public abstract RegularFileProperty getClientFile();
    @OutputFile public abstract RegularFileProperty getServerFile();

    @TaskAction
    public void generate() throws IOException {
        write(getClientFile(), "Weft Client", "runClient");
        write(getServerFile(), "Weft Server", "runServer");
    }

    private void write(RegularFileProperty output, String name, String task) throws IOException {
        var path = output.get().getAsFile().toPath();
        Files.createDirectories(path.getParent());
        Files.writeString(path, """
                <component name="ProjectRunConfigurationManager">
                  <configuration default="false" name="%s" type="GradleRunConfiguration" factoryName="Gradle">
                    <ExternalSystemSettings>
                      <option name="externalProjectPath" value="$PROJECT_DIR$" />
                      <option name="externalSystemIdString" value="GRADLE" />
                      <option name="taskNames">
                        <list><option value="%s" /></list>
                      </option>
                    </ExternalSystemSettings>
                    <method v="2" />
                  </configuration>
                </component>
                """.formatted(name, xml(getTaskPrefix().get() + task)));
    }

    private static String xml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;");
    }
}
