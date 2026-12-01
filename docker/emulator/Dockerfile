FROM eclipse-temurin:25-jdk-noble

ARG CMDLINE_TOOLS_VERSION=13114758
ARG AVDSLIM_VERSION=v1.0.17
ARG API_LEVEL=35
ARG COMPILE_SDK=37
ARG BUILD_TOOLS=36.0.0

ENV ANDROID_HOME=/opt/android-sdk \
    ANDROID_AVD_HOME=/opt/android-avd \
    HOME=/home/dev \
    GRADLE_USER_HOME=/home/dev/.gradle \
    AVD_NAME=Movies_API_${API_LEVEL}
ENV PATH=${ANDROID_HOME}/cmdline-tools/latest/bin:${ANDROID_HOME}/platform-tools:${ANDROID_HOME}/emulator:${PATH}

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        curl unzip git git-lfs procps \
        libasound2t64 libbsd0 libdbus-1-3 libfontconfig1 libgl1 libnss3 libpulse0 \
        libx11-6 libx11-xcb1 libxcb1 libxcomposite1 libxcursor1 libxdamage1 libxext6 \
        libxfixes3 libxi6 libxkbcommon0 libxkbfile1 libxrandr2 libxrender1 libxtst6 \
    && rm -rf /var/lib/apt/lists/*

RUN curl -fsSL -o /tmp/cmdline-tools.zip \
        "https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_VERSION}_latest.zip" \
    && mkdir -p "${ANDROID_HOME}/cmdline-tools" \
    && unzip -q /tmp/cmdline-tools.zip -d "${ANDROID_HOME}/cmdline-tools" \
    && mv "${ANDROID_HOME}/cmdline-tools/cmdline-tools" "${ANDROID_HOME}/cmdline-tools/latest" \
    && rm /tmp/cmdline-tools.zip \
    && yes | sdkmanager --licenses > /dev/null \
    && sdkmanager --install \
        "platform-tools" \
        "emulator" \
        "platforms;android-${COMPILE_SDK}" \
        "build-tools;${BUILD_TOOLS}" \
        "system-images;android-${API_LEVEL};google_apis;x86_64" > /dev/null

RUN tarball="avdslim_${AVDSLIM_VERSION}_linux_amd64.tar.gz" \
    && base="https://github.com/kdbhalala/avdslim/releases/download/${AVDSLIM_VERSION}" \
    && cd /tmp \
    && curl -fsSLO "${base}/${tarball}" \
    && curl -fsSLO "${base}/checksums.txt" \
    && grep " ${tarball}\$" checksums.txt | sha256sum -c - \
    && tar -xzf "${tarball}" \
    && find /tmp -type f -name avdslim -exec install -m 0755 {} /usr/local/bin/avdslim \; \
    && rm -rf /tmp/* \
    && avdslim version

RUN mkdir -p "${ANDROID_AVD_HOME}" "${HOME}/.gradle" "${HOME}/.android" \
    && avdslim create "${AVD_NAME}" --api="${API_LEVEL}" --device=pixel_6 \
    && chmod -R a+rwX "${ANDROID_HOME}" "${ANDROID_AVD_HOME}" "${HOME}"

COPY entrypoint.sh /usr/local/bin/movies-emulator
RUN chmod 0755 /usr/local/bin/movies-emulator

WORKDIR /workspace
ENTRYPOINT ["movies-emulator"]
CMD ["scripts/run-ui-tests.sh"]
