# syntax=docker/dockerfile:1
# 通用后端服务镜像：通过 ARG MODULE 指定要构建的模块
# 用法：docker build --build-arg MODULE=credit-gateway -t credit-gateway:1.0.0 .
FROM maven:3.10.2-eclipse-temurin-27 AS build
ARG MODULE
WORKDIR /workspace
COPY pom.xml ./
COPY credit-common/pom.xml credit-common/
COPY credit-gateway/pom.xml credit-gateway/
COPY credit-auth/pom.xml credit-auth/
COPY credit-user/pom.xml credit-user/
COPY credit-competition/pom.xml credit-competition/
COPY credit-apply/pom.xml credit-apply/
COPY credit-community/pom.xml credit-community/
RUN mvn -B -q -pl credit-common,${MODULE} -am -DskipTests dependency:go-offline || true
COPY . .
RUN mvn -B -q -pl credit-common,${MODULE} -am -DskipTests package

FROM eclipse-temurin:17-jre
ARG MODULE
ENV TZ=Asia/Shanghai \
    JAVA_OPTS="-Xms256m -Xmx512m"
WORKDIR /app
COPY --from=build /workspace/${MODULE}/target/${MODULE}-*.jar /app/app.jar
EXPOSE 8080 9000 9001 9002 9003 9004
# 若挂载了演示证明图片（/demo-uploads），首次启动时补齐到上传目录（不覆盖已上传文件）
ENTRYPOINT ["sh", "-c", "if [ -d /demo-uploads ] && [ -d /data/uploads ]; then cp -n /demo-uploads/* /data/uploads/ 2>/dev/null || true; fi; exec java $JAVA_OPTS -jar /app/app.jar"]
