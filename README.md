# api2h2 (API → H2 DB Ingestor)

A module that fetches data from APIs and stores/upserts it into an H2 database.  
External configuration (`config.yaml`) allows flexible setup of API URLs, table names, and database connection details.

---

## ✨ Features

1. **Configuration-driven**
   - Manage API URLs, table names, and DB connection settings via an external `config.yaml`
   - No code changes required for switching APIs or tables

2. **Multiple API support**
   - Supports multiple APIs (`apis` list in the config)
   - Each API maps to its own H2 table

3. **Automatic schema inference**
   - Analyzes JSON fields from API responses to create table schema automatically
   - Column name = JSON key
   - Column type = inferred based on value (INTEGER, BIGINT, DOUBLE, DATE, TIMESTAMP, VARCHAR)

4. **UPSERT support**
   - When `upsert_keys` are provided: uses those keys as unique constraints
   - When `upsert_keys` are not provided: generates a hash of the entire row and stores it in a special `_row_hash` column to act as a synthetic primary key

5. **Logging**
   - Configurable via `logback.xml` (console + file logging)
   - Errors and execution progress are recorded

---

## 📂 Project Structure

```
H2_Ingestor_Module/
├─ src/main/java/com/repia/moudle/
│ ├─ Main.java # Entry point
│ ├─ Config.java # YAML config loader
│ ├─ ApiSpec.java # API configuration object
│ ├─ H2Client.java # H2 DB client
│ ├─ SchemaInferer.java # JSON → SQL schema inference
│ └─ ...
├─ src/main/resources/
│ └─ logback.xml # Logging configuration
├─ config.yaml # External configuration
└─ README.md
```

---

## ⚙️ Example config.yaml
```yaml
# H2 JDBC settings
h2:
  url: "jdbc:h2:tcp://127.0.0.1:7102/{SID}"
  username: "sa"
  password: "1234"

# Log directory
logs:
  dir: "./logs"

# HTTP timeout (ms)
http:
  connectTimeout: 10000
  readTimeout: 30000

# API list
apis:
  - name: "dummy"
    url: "https://microsoftedge.github.io/Demos/json-dummy-data/64KB.json"
    table: "DUMMY_ARTICLES"
    upsert_keys: ["id"]
    date_patterns: ["yyyyMMdd"]
```

## Key Concepts
```text
upsert_keys

If specified: used as unique key(s) for UPSERT

If not specified: generates a row hash and stores it in _row_hash, acting like a synthetic primary key

SchemaInferer

Infers SQL column types from API JSON responses

Used for both table creation and binding values in PreparedStatements
```

## HOW TO RUN
```shell
mvn clean package

java -jar target/api2h2-jar-with-dependencies.jar ./config.yaml
```

## TODO
- Add retry logic for failed API calls

- Extend support to other databases (PostgreSQL/MySQL)

- Add unit/integration tests