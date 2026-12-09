package net.sculknet.sculkprotect.api;

import java.nio.file.Path;
import javax.sql.DataSource;

public interface DatabaseExtension extends SculkProtectExtension {
    DataSource getDataSource(Path path);
}
