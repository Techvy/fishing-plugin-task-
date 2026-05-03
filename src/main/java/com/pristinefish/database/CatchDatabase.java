package com.pristinefish.database;

import com.pristinefish.config.PristineConfig;
import com.pristinefish.model.StoredCatch;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class CatchDatabase implements AutoCloseable {

    private final JavaPlugin plugin;
    private HikariDataSource pool;
    private String tableNameEscaped;

    public CatchDatabase(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public synchronized void reopen(PristineConfig.StorageEnvelope envelope, File dataFolder) throws SQLException {
        closeQuietly();
        HikariConfig hc = new HikariConfig();
        hc.setPoolName("PristineFish-SQL");
        switch (envelope.kind()) {
            case SQLITE -> {
                PristineConfig.StorageSqlite s = envelope.sqlite();
                if (s == null) throw new SQLException("Malformed sqlite envelope");
                String tpl = s.jdbcPath().replace("{plugin-folder}", dataFolder.getAbsolutePath());
                File dbFile = new File(tpl);
                File parent = dbFile.getParentFile();
                if (parent != null && !parent.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    parent.mkdirs();
                }
                hc.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
                hc.setDriverClassName("org.sqlite.JDBC");
                hc.setMaximumPoolSize(Math.min(16, Math.max(2, Runtime.getRuntime().availableProcessors())));
                hc.setIdleTimeout(0);
                hc.setConnectionTestQuery("SELECT 1");
                this.tableNameEscaped = sanitizeIdentifier(s.tablePrefix() + "fish_catches");
            }
            case MYSQL -> {
                PristineConfig.StorageMysql mysql = envelope.mysql();
                if (mysql == null) throw new SQLException("Malformed mysql envelope");
                String jdbc = String.format(Locale.ROOT,
                        "jdbc:mysql://%s:%d/%s?sslMode=%s&useUnicode=true&characterEncoding=utf8",
                        mysql.host(),
                        mysql.port(),
                        mysql.database(),
                        mysql.useSsl() ? "REQUIRED" : "DISABLED"
                );
                hc.setJdbcUrl(jdbc);
                hc.setUsername(mysql.username());
                hc.setPassword(mysql.password());
                hc.setDriverClassName(com.mysql.cj.jdbc.Driver.class.getName());
                hc.setMaximumPoolSize(Math.max(2, mysql.poolSize()));
                this.tableNameEscaped = sanitizeIdentifier(mysql.tablePrefix() + "fish_catches");
            }
        }

        pool = new HikariDataSource(hc);
        migrate(envelope.kind());

        plugin.getLogger().info("Database online — table `" + tableNameEscaped + "` (" + envelope.kind().name().toLowerCase(Locale.ROOT) + ").");
    }

    /** Allow only alphanumeric + underscore identifiers after prefix merge. */
    private static String sanitizeIdentifier(String identifier) {
        return identifier.replaceAll("[^a-zA-Z0-9_]", "_");
    }

    private void migrate(PristineConfig.StorageKind kind) throws SQLException {
        try (Connection conn = pool.getConnection(); Statement st = conn.createStatement()) {
            if (kind == PristineConfig.StorageKind.SQLITE) {
                st.execute("""
                        CREATE TABLE IF NOT EXISTS `%s` (
                          `id` INTEGER PRIMARY KEY AUTOINCREMENT,
                          `uuid` VARCHAR(36) NOT NULL,
                          `fish_id` VARCHAR(64) NOT NULL,
                          `rarity` VARCHAR(32) NOT NULL,
                          `weight_kg` REAL NOT NULL,
                          `length_cm` REAL NOT NULL,
                          `biome` VARCHAR(128) DEFAULT NULL,
                          `world_name` VARCHAR(128) DEFAULT NULL,
                          `caught_at_epoch_ms` BIGINT NOT NULL
                        );
                        """.formatted(tableNameEscaped));
                st.execute(("CREATE INDEX IF NOT EXISTS `%s_idx_player` ON `%s` (`uuid`, `id` DESC)")
                        .formatted(tableNameEscaped, tableNameEscaped));
            } else {
                st.execute("""
                        CREATE TABLE IF NOT EXISTS `%s` (
                          `id` BIGINT NOT NULL AUTO_INCREMENT,
                          `uuid` VARCHAR(36) NOT NULL,
                          `fish_id` VARCHAR(64) NOT NULL,
                          `rarity` VARCHAR(32) NOT NULL,
                          `weight_kg` DOUBLE NOT NULL,
                          `length_cm` DOUBLE NOT NULL,
                          `biome` VARCHAR(128) DEFAULT NULL,
                          `world_name` VARCHAR(128) DEFAULT NULL,
                          `caught_at_epoch_ms` BIGINT NOT NULL,
                          PRIMARY KEY (`id`),
                          KEY `%s_idx_player` (`uuid`, `id` DESC)
                        ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
                        """.formatted(tableNameEscaped, tableNameEscaped));
            }
        }
    }

    public void insert(UUID player,
                       String fishId,
                       String rarity,
                       double weightKg,
                       double lengthCm,
                       String biomeKey,
                       String worldName,
                       Instant when) throws SQLException {
        try (Connection c = pool.getConnection(); PreparedStatement ps = c.prepareStatement("""
                INSERT INTO `%s`
                  (`uuid`,`fish_id`,`rarity`,`weight_kg`,`length_cm`,`biome`,`world_name`,`caught_at_epoch_ms`)
                VALUES (?,?,?,?,?,?,?,?)
                """.formatted(tableNameEscaped))) {
            ps.setString(1, player.toString());
            ps.setString(2, truncate(fishId, 62));
            ps.setString(3, truncate(rarity, 30));
            ps.setDouble(4, weightKg);
            ps.setDouble(5, lengthCm);
            ps.setString(6, biomeKey == null ? null : truncate(biomeKey, 126));
            ps.setString(7, worldName == null ? null : truncate(worldName, 126));
            ps.setLong(8, when.toEpochMilli());
            ps.executeUpdate();
        }
    }

    public List<StoredCatch> fetchPage(UUID player, int offset, int limit) throws SQLException {
        try (Connection c = pool.getConnection(); PreparedStatement ps = c.prepareStatement("""
                SELECT `id`,`fish_id`,`rarity`,`weight_kg`,`length_cm`,`biome`,`world_name`,`caught_at_epoch_ms`
                  FROM `%s`
                 WHERE `uuid`=?
                 ORDER BY `id` DESC
                 LIMIT ? OFFSET ?
                """.formatted(tableNameEscaped))) {
            ps.setString(1, player.toString());
            ps.setInt(2, Math.max(1, limit));
            ps.setInt(3, Math.max(0, offset));
            ResultSet rs = ps.executeQuery();
            List<StoredCatch> out = new ArrayList<>();
            while (rs.next()) {
                out.add(StoredCatch.fromRow(
                        rs.getLong("id"),
                        rs.getString("fish_id"),
                        rs.getString("rarity"),
                        rs.getDouble("weight_kg"),
                        rs.getDouble("length_cm"),
                        rs.getString("biome"),
                        rs.getString("world_name"),
                        Instant.ofEpochMilli(rs.getLong("caught_at_epoch_ms"))
                ));
            }
            return out;
        }
    }

    public int count(UUID player) throws SQLException {
        try (Connection c = pool.getConnection(); PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM `%s` WHERE `uuid`=?".formatted(tableNameEscaped)
        )) {
            ps.setString(1, player.toString());
            ResultSet rs = ps.executeQuery();
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }

    private void closeQuietly() {
        if (pool != null && !pool.isClosed()) {
            pool.close();
            pool = null;
        }
    }

    public boolean alive() {
        return pool != null && !pool.isClosed();
    }

    @SuppressWarnings("unused")
    public JavaPlugin pluginOwner() {
        return plugin;
    }

    @Override
    public void close() {
        closeQuietly();
    }
}
