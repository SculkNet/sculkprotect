package net.sculknet.sculkprotect.database;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import net.sculknet.sculkprotect.config.SculkProtectConfig;

public final class BuiltinDataSource {
    private BuiltinDataSource() {
    }

    public static DataSource create(SculkProtectConfig.Database settings) {
        if ("sqlite".equals(settings.type())) {
            return null;
        }
        boolean postgres = "postgresql".equals(settings.type());
        String scheme = postgres ? "postgresql" : "mariadb";
        String host = settings.host();
        if (host.contains(":") && !host.startsWith("[")) {
            host = "[" + host + "]";
        }
        String properties = settings.properties().strip();
        if (properties.startsWith("?")) {
            properties = properties.substring(1);
        }
        if (!postgres) {
            properties = "permitMysqlScheme=true" + (properties.isBlank() ? "" : "&" + properties);
        }
        String url = "jdbc:" + scheme + "://" + host + ":" + settings.port() + "/" + settings.database();
        if (!properties.isBlank()) {
            url += "?" + properties;
        }
        HikariDataSource source = new HikariDataSource();
        source.setDriverClassName(postgres ? "org.postgresql.Driver" : "org.mariadb.jdbc.Driver");
        source.setJdbcUrl(url);
        source.setUsername(settings.username());
        source.setPassword(settings.password());
        source.setMaximumPoolSize(settings.maxPoolSize());
        return source;
    }
}
