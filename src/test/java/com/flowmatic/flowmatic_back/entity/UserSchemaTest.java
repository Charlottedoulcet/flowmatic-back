package com.flowmatic.flowmatic_back.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.registry.StandardServiceRegistry;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.tool.schema.internal.SchemaCreatorImpl;
import org.junit.jupiter.api.Test;

/** Production runs ddl-auto=update on a table that already has rows: a new NOT NULL column needs a DB default. */
class UserSchemaTest {

  @Test
  void tokenVersionColumn_hasADatabaseDefault_soExistingRowsCanBeMigrated() {
    StandardServiceRegistry registry = new StandardServiceRegistryBuilder()
        .applySettings(Map.of("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect",
            "hibernate.boot.allow_jdbc_metadata_access", false))
        .build();
    try {
      var sources = new MetadataSources(registry);
      for (Class<?> entity : new Class<?>[] { User.class, Agency.class }) {
        sources.addAnnotatedClass(entity);
      }
      String users = new SchemaCreatorImpl(registry).generateCreationCommands(sources.buildMetadata(), false)
          .stream().filter(sql -> sql.startsWith("create table users ")).findFirst().orElseThrow();

      assertThat(users).contains("token_version integer default 0 not null");
    } finally {
      StandardServiceRegistryBuilder.destroy(registry);
    }
  }
}
