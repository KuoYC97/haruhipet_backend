# 建置階段：以 Maven 打包成可執行 jar（略過測試，測試由 CI 執行）
# Maven 版本須與 .mvn/wrapper/maven-wrapper.properties 一致
FROM maven:3.9.12-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml maven-settings.xml ./
RUN mvn -s maven-settings.xml -q -B dependency:go-offline
COPY src src
RUN mvn -s maven-settings.xml -q -B clean package -DskipTests

# 執行階段：只帶 JRE 與 jar，並以非 root 使用者執行
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home app
COPY --from=build /app/target/*.jar app.jar
USER app
# 平台指定 PORT 時使用之，否則 6021；記憶體上限依容器比例分配，適用小記憶體方案
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC"
EXPOSE 6021
CMD ["sh", "-c", "exec java $JAVA_OPTS -Dserver.port=${PORT:-6021} -jar app.jar"]
