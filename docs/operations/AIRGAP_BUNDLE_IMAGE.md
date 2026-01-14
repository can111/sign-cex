## Air‑gapped bundle'ları Docker imajına gömme ve sunucuda çıkarma

### Amaç
- `dist/` altındaki airgap zip paketlerini tek bir Docker imajına koymak
- İmajı registry'e (Docker Hub) push etmek
- Hedef sunucuda imajı pull edip içindeki zip'leri kopyalamak ve temizlik yapmak

---

## Dockerfile (bundle imajı)
Bu dosyayı `docker/Dockerfile.bundle` olarak kaydedin:

```dockerfile
FROM alpine:3.20

LABEL org.opencontainers.image.title="cex-signature-service-bundles" \
      org.opencontainers.image.description="Image containing airgap bundle zip(s) from dist/" \
      org.opencontainers.image.source="https://github.com/Xbank/cex-signature-service"

RUN mkdir -p /bundles

# Tüm airgap zip'lerini imajın içine kopyala
COPY dist/*.zip /bundles/

# Bilgi amaçlı; container çalışınca /bundles'ı listeler
CMD ["/bin/sh", "-lc", "ls -lah /bundles"]
```

---

## Build ve (opsiyonel) push

```bash
# Proje kök dizininden çalıştırın
TAG=$(date +%Y%m%d_%H%M%S)
IMAGE="<dockerhub_user_or_org>/cex-bundles:${TAG}"

# İmajı build et (dist/*.zip dosyaları imaj içine gömülür)
docker build -f docker/Dockerfile.bundle -t "$IMAGE" .

# (Opsiyonel) Docker Hub'a push et
docker login
docker push "$IMAGE"
```

Notlar:
- `<dockerhub_user_or_org>` kısmını kendi kullanıcı/organizasyon adınızla değiştirin.
- dist altında birden çok zip varsa hepsi `/bundles/` altına kopyalanır.

---

## Hedef sunucuda: zip dosyalarını çıkarma ve temizlik

```bash
# 1) İmajı çek (push ettiyseniz)
IMAGE="<dockerhub_user_or_org>/cex-bundles:<tag>"
docker pull "$IMAGE"

# 2) Geçici bir container oluştur (çalıştırmadan)
CID=$(docker create "$IMAGE")

# 3) Zip'leri kopyala (tamamını ./bundles klasörüne al)
mkdir -p ./bundles
docker cp "$CID":/bundles/. ./bundles/

# 4) Geçici container'ı sil
docker rm "$CID"

# 5) (Opsiyonel) İmajı kaldır (disk temizliği)
docker rmi "$IMAGE" || true

# 6) (Opsiyonel) Çıkan zip'leri listele
ls -lah ./bundles
```

### Container oluşturmadan tek dosyayı akıtma (run + cat)

Container başlatmadan, `docker run --rm --entrypoint cat` ile spesifik zip'i doğrudan stdout'a akıtabilirsiniz:

```bash
IMAGE="<dockerhub_user_or_org>/cex-bundles:<tag>"
docker run --rm --entrypoint cat "$IMAGE" /bundles/airgap_YYYYMMDD_HHMMSS.zip > ./airgap.zip
```

Not: Docker, doğrudan “image’dan kopyalama” sağlamaz; en azından bir container objesi (create/run) gerekir. Yukarıdaki iki yöntem (create+cp veya run+cat) container’ı çalıştırmadan veya kısa ömürlü olarak kullanır.

İpucu:
- Tek bir zip gerekiyorsa belirli dosyayı kopyalayın: `docker cp "$CID":/bundles/airgap_YYYYMMDD_HHMMSS.zip ./`.
- Registry kullanmayacaksanız, build ettiğiniz makineden tar aktarabilirsiniz: `docker save "$IMAGE" | ssh <host> docker load`.


