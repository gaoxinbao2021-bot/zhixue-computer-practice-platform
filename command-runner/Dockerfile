FROM debian:12-slim
ENV DEBIAN_FRONTEND=noninteractive PYTHONDONTWRITEBYTECODE=1 PYTHONUNBUFFERED=1
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates wget bash coreutils findutils grep sed procps python3 iptables \
 && wget -qO /tmp/packages-microsoft-prod.deb https://packages.microsoft.com/config/debian/12/packages-microsoft-prod.deb \
 && dpkg -i /tmp/packages-microsoft-prod.deb && apt-get update \
 && apt-get install -y --no-install-recommends powershell=7.6.9-1.deb \
 && rm -f /tmp/packages-microsoft-prod.deb && apt-get purge -y --auto-remove wget && rm -rf /var/lib/apt/lists/*
WORKDIR /opt/command-runner
COPY runner.py /opt/command-runner/runner.py
COPY tests /opt/command-runner/tests
EXPOSE 8090
CMD ["python3","/opt/command-runner/runner.py"]