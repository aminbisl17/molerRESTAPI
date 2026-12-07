package com.example.moler;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Starts the whole Spring context without a database, so wiring errors
// (e.g. a bean that can't be created) fail here instead of on Azure.
// The datasource points nowhere: Hibernate is told the dialect and not to read JDBC metadata,
// and nothing connects at startup. SECRET_KEY is a throwaway test value.
@SpringBootTest(properties = {
		"SPRING_DATASOURCE_URL=jdbc:sqlserver://localhost:1;databaseName=test;loginTimeout=1",
		"SPRING_DATASOURCE_USERNAME=test",
		"SPRING_DATASOURCE_PASSWORD=test",
		"SECRET_KEY=test-only-secret-key-0123456789abcdef0123456789abcdef",
		"spring.jpa.database-platform=org.hibernate.dialect.SQLServerDialect",
		"spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false"
})
class MolerApplicationTests {

	@Test
	void contextLoads() {
	}

}
