FROM ghcr.io/open-feature/flagd:latest

# Git에서 받은 JSON을 이미지에 포함
COPY flags.flagd.json /etc/flagd/flags.flagd.json

# flagd 서버 실행
CMD ["start", "--uri", "file:/etc/flagd/flags.flagd.json"]