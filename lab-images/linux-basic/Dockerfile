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

RUN mkdir -p /workspace/incident /workspace/data /workspace/db /workspace/dns \
    && printf '%s\n' \
        '203.0.113.10 - - [16/Sep/2026:10:00:01 +0000] "GET /index.html HTTP/1.1" 200 1024 0.012' \
        '203.0.113.10 - - [16/Sep/2026:10:00:05 +0000] "GET /style.css HTTP/1.1" 200 512 0.008' \
        '198.51.100.23 - - [16/Sep/2026:10:00:12 +0000] "POST /api/login HTTP/1.1" 401 90 0.021' \
        '198.51.100.23 - - [16/Sep/2026:10:00:20 +0000] "GET /api/orders HTTP/1.1" 500 120 2.310' \
        '192.0.2.55 - - [16/Sep/2026:10:01:03 +0000] "GET /index.html HTTP/1.1" 200 1024 0.015' \
        '192.0.2.55 - - [16/Sep/2026:10:01:11 +0000] "GET /missing.png HTTP/1.1" 404 45 0.004' \
        '203.0.113.10 - - [16/Sep/2026:10:02:47 +0000] "GET /api/report HTTP/1.1" 502 0 3.500' \
        '198.51.100.23 - - [16/Sep/2026:10:03:10 +0000] "DELETE /api/data HTTP/1.1" 403 60 0.010' \
        '203.0.113.10 - - [16/Sep/2026:10:03:55 +0000] "GET /api/report HTTP/1.1" 503 0 4.100' \
        '203.0.113.10 - - [16/Sep/2026:10:04:02 +0000] "GET /health HTTP/1.1" 200 3 0.002' \
        '198.51.100.23 - - [16/Sep/2026:10:04:30 +0000] "GET /api/orders HTTP/1.1" 500 120 2.900' \
        '203.0.113.10 - - [16/Sep/2026:10:05:00 +0000] "GET /api/report HTTP/1.1" 500 120 1.750' \
        > /workspace/incident/nginx-access.log \
    && printf '%s\n' \
        '2026-09-16 09:00:00 INFO  application started' \
        '2026-09-16 09:01:12 ERROR database connection timeout' \
        '2026-09-16 09:02:03 INFO  retrying request' \
        '2026-09-16 09:03:47 ERROR upstream service unavailable' \
        '2026-09-16 09:10:15 WARN  cache miss ratio high' \
        '2026-09-16 10:00:01 INFO  health check ok' \
        '2026-09-16 10:01:22 ERROR database connection timeout' \
        '2026-09-16 10:02:40 ERROR disk usage above 90%' \
        '2026-09-16 11:05:00 ERROR upstream service unavailable' \
        '2026-09-16 11:05:31 WARN  retry scheduled' \
        > /workspace/incident/service.log \
    && printf '%s\n' \
        'order_id,customer_id,amount,status,created_at' \
        '1001,1,120.50,paid,2026-09-10' \
        '1002,2,80.00,refunded,2026-09-11' \
        '1003,1,220.00,paid,2026-09-12' \
        '1004,3,15.00,pending,2026-09-12' \
        '1005,2,300.00,paid,2026-09-13' \
        '1006,1,45.00,cancelled,2026-09-14' \
        > /workspace/data/orders.csv \
    && printf '%s\n' \
        'customer_id,name,city,level' \
        '1,alice,beijing,gold' \
        '2,bob,shanghai,silver' \
        '3,carol,beijing,bronze' \
        > /workspace/data/customers.csv \
    && chown -R student:student /workspace/incident /workspace/data /workspace/db /workspace/dns

ENV HOME=/home/student
WORKDIR /workspace
USER student

CMD ["sleep", "infinity"]
