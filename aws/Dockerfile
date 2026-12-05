FROM eclipse-temurin:21-jre

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --home /opt/nonno --shell /usr/sbin/nologin nonno

COPY backend/build/install/backend/ /opt/nonno/
COPY sql/ /opt/nonno/sql/

RUN mkdir -p /opt/nonno/geocoding-cache /opt/nonno/private-files \
    && chmod +x /opt/nonno/bin/backend \
    && chown -R nonno:nonno /opt/nonno

USER nonno
WORKDIR /opt/nonno
EXPOSE 8080
ENTRYPOINT ["/opt/nonno/bin/backend"]
