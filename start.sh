CONFIG_FILE="./config.yaml"
JAR_FILE="target/api2h2-1.0-SNAPSHOT-jar-with-dependencies.jar"

if [ ! -f "$CONFIG_FILE" ]; then
  echo "❌ Config file not found: $CONFIG_FILE"
  exit 1
fi

if [ ! -f "$JAR_FILE" ]; then
  echo "❌ Jar file not found: $JAR_FILE"
  echo "👉 Please run: mvn clean package"
  exit 1
fi

echo "✅ Starting api2h2..."
java -jar "$JAR_FILE" "$CONFIG_FILE"