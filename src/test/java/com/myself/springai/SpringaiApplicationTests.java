package com.myself.springai;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class SpringaiApplicationTests {

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void contextLoads() {
	}

	@Test
	void schemaAndDataAreInitialized() {
		Integer payOrders = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM pay_order", Integer.class);
		Integer categories = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM category", Integer.class);
		Integer consumeRecords = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM consume_record", Integer.class);

		assertThat(payOrders).isEqualTo(2);
		assertThat(categories).isEqualTo(3);
		assertThat(consumeRecords).isEqualTo(5);
	}

	@Test
	void metadataListsBusinessTables() throws Exception {
		// 复刻 TextToSqlAgent.loadSchemaDescription 的过滤逻辑，确保内层提示词能读到三张业务表
		Set<String> tables = new HashSet<>();
		try (Connection connection = jdbcTemplate.getDataSource().getConnection()) {
			DatabaseMetaData metaData = connection.getMetaData();
			try (ResultSet rs = metaData.getTables(null, null, "%", null)) {
				while (rs.next()) {
					String schema = rs.getString("TABLE_SCHEM");
					String type = rs.getString("TABLE_TYPE");
					if (schema != null && schema.equalsIgnoreCase("INFORMATION_SCHEMA")) {
						continue;
					}
					if (!"TABLE".equalsIgnoreCase(type) && !"BASE TABLE".equalsIgnoreCase(type)) {
						continue;
					}
					tables.add(rs.getString("TABLE_NAME").toLowerCase(Locale.ROOT));
				}
			}
		}
		assertThat(tables).contains("pay_order", "category", "consume_record");
	}
}
