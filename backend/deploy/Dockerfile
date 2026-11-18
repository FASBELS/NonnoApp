FROM eclipse-temurin:21-jre

RUN useradd --system --home /opt/nonno --shell /usr/sbin/nologin nonno
COPY backend/build/install/backend/ /opt/nonno/
RUN mkdir -p /opt/nonno/geocoding-cache /opt/nonno/private-files && chmod +x /opt/nonno/bin/backend && chown -R nonno:nonno /opt/nonno

USER nonno
WORKDIR /opt/nonno
EXPOSE 8080
ENTRYPOINT ["/opt/nonno/bin/backend"]
