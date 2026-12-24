FROM eclipse-temurin:17-jre
WORKDIR /app
COPY deploy/jar-part-01 deploy/jar-part-02 deploy/jar-part-03 deploy/jar-part-04 ./
RUN cat jar-part-01 jar-part-02 jar-part-03 jar-part-04 > app.jar && rm jar-part-*
EXPOSE 8080
CMD ["java", "-jar", "app.jar"]
