package com.school;

import com.school.entity.EmailAttachment;
import com.school.entity.EmailNotification;
import com.school.entity.EmailTemplate;
import com.school.entity.MediaContent;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.mapping.Column;
import org.hibernate.mapping.PersistentClass;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests run on H2, which is lenient about column types. This builds Hibernate's mapping with the MySQL
 * dialect (no database needed) to check the column types Hibernate will validate against on a real MySQL server.
 */
class MySqlMappingTest {

    private StandardServiceRegistry registry;

    @AfterEach
    void close() {
        StandardServiceRegistryBuilder.destroy(registry);
    }

    @Test
    void emailColumnsMatchTheV4MigrationOnMySql() {
        registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false")
                .build();
        Metadata metadata = new MetadataSources(registry)
                .addAnnotatedClasses(EmailNotification.class, EmailTemplate.class, EmailAttachment.class,
                        com.school.entity.User.class, com.school.entity.Role.class)
                .buildMetadata();
        assertThat(sqlType(metadata, EmailNotification.class, "htmlBody")).isEqualToIgnoringCase("mediumtext");
        assertThat(sqlType(metadata, EmailNotification.class, "textBody")).isEqualToIgnoringCase("mediumtext");
        assertThat(sqlType(metadata, EmailTemplate.class, "htmlBody")).isEqualToIgnoringCase("mediumtext");
        assertThat(sqlType(metadata, EmailAttachment.class, "content")).isEqualToIgnoringCase("longblob");
    }

    /**
     * Hibernate checks the columns when the application starts. H2 in MySQL mode forgives differences that MySQL does not,
     * so the types Hibernate expects on MySQL are compared with the migrations here.
     */
    @Test
    void columnsAddedByTheNewestMigrationsMatchOnMySql() throws Exception {
        registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false")
                .applySetting("hibernate.physical_naming_strategy", "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy")
                .build();
        MetadataSources sources = new MetadataSources(registry);
        for (java.io.File f : new java.io.File("src/main/java/com/school/entity").listFiles((d, n) -> n.endsWith(".java"))) {
            Class<?> type = Class.forName("com.school.entity." + f.getName().replace(".java", ""));
            if (type.isAnnotationPresent(jakarta.persistence.Entity.class)) {
                sources.addAnnotatedClass(type);
            }
        }
        Metadata metadata = sources.buildMetadata();
        java.util.Map<String, String> written = new java.util.HashMap<>();
        for (String file : new String[]{"V103__accounts_branding_permissions.sql", "V104__homework_leave_documents.sql"}) {
            String table = null;
            for (String line : java.nio.file.Files.readAllLines(java.nio.file.Path.of("src/main/resources/db/migration/" + file))) {
                var create = java.util.regex.Pattern.compile("^CREATE TABLE (\\w+)").matcher(line);
                var alter = java.util.regex.Pattern.compile("^ALTER TABLE (\\w+) ADD COLUMN (\\w+) (\\w+)").matcher(line);
                var column = java.util.regex.Pattern.compile("^    ([a-z_]+) +([A-Z]+)").matcher(line);
                if (create.find()) {
                    table = create.group(1);
                } else if (alter.find()) {
                    written.put(alter.group(1) + "." + alter.group(2), alter.group(3));
                } else if (table != null && column.find()) {
                    written.put(table + "." + column.group(1), column.group(2));
                }
            }
        }
        java.util.Map<String, String> same = java.util.Map.of("bit", "boolean", "integer", "int");
        int compared = 0;
        for (PersistentClass entity : metadata.getEntityBindings()) {
            for (Column c : entity.getTable().getColumns()) {
                String sql = written.get(entity.getTable().getName() + "." + c.getName());
                if (sql != null) {
                    String expected = c.getSqlType(metadata).toLowerCase().replaceAll("\\(.*", "").trim();
                    assertThat(sql.toLowerCase()).as(entity.getTable().getName() + "." + c.getName()).isEqualTo(same.getOrDefault(expected, expected));
                    compared++;
                }
            }
        }
        assertThat(compared).isGreaterThan(50);
    }

    private static String sqlType(Metadata metadata, Class<?> entity, String property) {
        PersistentClass pc = metadata.getEntityBinding(entity.getName());
        return pc.getProperty(property).getColumns().get(0).getSqlType(metadata);
    }

    @Test
    void mediaContentIsLongblobOnMySql() {
        registry = new StandardServiceRegistryBuilder()
                .applySetting("hibernate.dialect", "org.hibernate.dialect.MySQLDialect")
                .applySetting("hibernate.boot.allow_jdbc_metadata_access", "false")
                .build();
        Metadata metadata = new MetadataSources(registry).addAnnotatedClass(MediaContent.class).buildMetadata();
        PersistentClass entity = metadata.getEntityBinding(MediaContent.class.getName());
        Column content = entity.getProperty("content").getColumns().get(0);
        assertThat(content.getSqlType(metadata)).isEqualToIgnoringCase("longblob");   // matches V3__media.sql
    }
}
