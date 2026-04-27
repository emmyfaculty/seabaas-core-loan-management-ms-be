# Docker Build Hardening Guide

This service uses Gradle and Spring Boot. The container hardening pattern is:

1. Build in a separate Gradle/JDK image.
2. Copy only `settings.gradle`, `build.gradle`, `src/main/java`, and `src/main/resources` into the build stage.
3. Do not copy `src/test`, `src/main/gen`, `.git`, `.github`, Postman files, local scripts, or build output.
4. Sanitize `${ENV:default}` values in `application*.yml` before `bootJar`, so packaged config does not contain usable internal URLs, credentials, keys, or tokens.
5. Compile without Java debug metadata.
6. Copy only the built jar into a distroless Java runtime image.
7. Run as a non-root user.
8. Do not enable heap dumps by default, because heap dumps can expose credentials, tokens, PII, and request payloads.

## Gradle Settings

Disable debug metadata in compiled classes:

```gradle
tasks.withType(JavaCompile).configureEach {
    options.debug = false
    options.compilerArgs.add('-g:none')
    options.compilerArgs.remove('-parameters')
}
```

## Docker Runtime Shape

The final stage should copy only the jar:

```dockerfile
COPY --from=build --chown=nonroot:nonroot /home/gradle/publish/app.jar /app/app.jar
USER nonroot
ENTRYPOINT ["java", "-Dserver.port=8080", "-jar", "/app/app.jar"]
```

## Reality Check

This reduces what is exposed, but Java bytecode can still be decompiled. For stronger resistance, evaluate ProGuard/R8 or GraalVM native-image carefully; Spring Boot reflection, proxies, annotations, and resource loading must be tested before using those in production.
