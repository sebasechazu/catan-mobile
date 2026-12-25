# Se arma con lo que deja `./gradlew :server:installDist`. El contexto es server/.
FROM eclipse-temurin:25-jre
SHELL ["/bin/bash", "-c"]
WORKDIR /app
COPY build/install/server/ ./
# Los .jar salen con los permisos de quien compila, y el servidor corre con otro usuario.
RUN chmod -R a+rX .
# Las clases ya cargadas, para que arranque más rápido. Vale solo para esta misma versión de Java y estas opciones.
# Se conecta a la base con un token inventado: lo rechaza, pero así también quedan cargadas las clases de esa conexión.
RUN export FIREBASE_PROJECT=ovejas-y-ladrillos SIN_CREDENCIALES=1 JAVA_OPTS="-XX:+UseSerialGC -XX:AOTCacheOutput=/app/server.aot"; \
    bin/server & \
    for i in $(seq 100); do (exec 3<>/dev/tcp/127.0.0.1/8080) 2>/dev/null && break; sleep 0.2; done; \
    exec 3<>/dev/tcp/127.0.0.1/8080; printf 'GET /salud HTTP/1.0\r\n\r\n' >&3; grep -q ok <&3; \
    kill %1; wait; test -s /app/server.aot
# TieredStopAtLevel=1 compila más rápido y menos a fondo: conviene en un servidor que se prende y se apaga.
ENV JAVA_OPTS="-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -XX:AOTCache=/app/server.aot"
USER 1000
CMD ["bin/server"]
