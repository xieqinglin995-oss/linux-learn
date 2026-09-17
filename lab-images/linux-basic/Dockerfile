FROM debian:bookworm-slim

RUN apt-get -o Acquire::Retries=3 update \
    && for attempt in 1 2 3; do \
        apt-get -o Acquire::Retries=3 install -y --no-install-recommends \
            bash coreutils findutils grep sed gawk util-linux procps iproute2 curl ca-certificates \
        && break; \
        if [ "$attempt" = "3" ]; then exit 1; fi; \
    done \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --create-home --shell /bin/bash student \
    && mkdir -p /workspace \
    && chown student:student /workspace \
    && printf '%s\n' \
        '2026-09-16 09:00:00 INFO application started' \
        '2026-09-16 09:01:12 ERROR database connection timeout' \
        '2026-09-16 09:02:03 INFO retrying request' \
        '2026-09-16 09:03:47 ERROR upstream service unavailable' \
        > /workspace/app.log \
    && chown student:student /workspace/app.log \
    && printf '%s\n' \
        '203.0.113.10 - - [16/Sep/2026:09:00:01 +0000] "GET /index.html HTTP/1.1" 200 1024' \
        '203.0.113.10 - - [16/Sep/2026:09:00:05 +0000] "GET /style.css HTTP/1.1" 200 512' \
        '198.51.100.23 - - [16/Sep/2026:09:01:12 +0000] "POST /api/login HTTP/1.1" 401 90' \
        '198.51.100.23 - - [16/Sep/2026:09:01:20 +0000] "GET /api/login HTTP/1.1" 200 120' \
        '192.0.2.55 - - [16/Sep/2026:09:02:03 +0000] "GET /index.html HTTP/1.1" 200 1024' \
        '192.0.2.55 - - [16/Sep/2026:09:02:11 +0000] "GET /missing.png HTTP/1.1" 404 45' \
        '203.0.113.10 - - [16/Sep/2026:09:03:47 +0000] "GET /index.html HTTP/1.1" 304 0' \
        '198.51.100.23 - - [16/Sep/2026:09:04:10 +0000] "DELETE /api/data HTTP/1.1" 403 60' \
        > /workspace/access.log \
    && chown student:student /workspace/access.log \
    && printf '%s\n' \
        'id,name,department,salary' \
        '1,alice,engineering,8500' \
        '2,bob,sales,6000' \
        '3,carol,engineering,9200' \
        '4,dave,marketing,5500' \
        '5,eve,sales,6200' \
        '6,frank,engineering,7800' \
        > /workspace/users.csv \
    && chown student:student /workspace/users.csv

ENV HOME=/home/student
WORKDIR /workspace
USER student

CMD ["sleep", "infinity"]
