#!/bin/bash

# 🏦 CEX Signature Service - Setup Script
# 
# Bu script, CEX Signature Service'i Docker Compose ile kurmak için hazırlanmıştır.
# Production kullanımı için gerekli güvenlik ayarlarını yapar.
#
# Kullanım:
# 1. Bu script'i çalıştırılabilir yapın: chmod +x setup-cex.sh
# 2. Script'i çalıştırın: ./setup-cex.sh
# 3. Sorulara cevap verin
# 4. Servisler otomatik olarak başlatılacak

set -e  # Hata durumunda script'i durdur

# Renkli output için
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Logo ve başlık
echo -e "${BLUE}"
cat << "EOF"
╔══════════════════════════════════════════════════════════════╗
║                    🏦 CEX Signature Service                   ║
║                    Setup & Deployment Script                 ║
╚══════════════════════════════════════════════════════════════╝
EOF
echo -e "${NC}"

# Fonksiyonlar
print_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

print_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

print_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

print_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# Gereksinimleri kontrol et
check_requirements() {
    print_info "Gereksinimler kontrol ediliyor..."
    
    # Docker kontrolü
    if ! command -v docker &> /dev/null; then
        print_error "Docker bulunamadı! Lütfen Docker'ı yükleyin."
        exit 1
    fi
    
    # Docker Compose kontrolü
    if ! command -v docker-compose &> /dev/null && ! docker compose version &> /dev/null; then
        print_error "Docker Compose bulunamadı! Lütfen Docker Compose'u yükleyin."
        exit 1
    fi
    
    # Docker daemon kontrolü
    if ! docker info &> /dev/null; then
        print_error "Docker daemon çalışmıyor! Lütfen Docker'ı başlatın."
        exit 1
    fi
    
    print_success "Tüm gereksinimler karşılanıyor."
}

# Environment dosyasını oluştur
setup_environment() {
    print_info "Environment dosyası oluşturuluyor..."
    
    if [ -f ".env" ]; then
        print_warning ".env dosyası zaten mevcut. Yedekleniyor..."
        cp .env .env.backup.$(date +%Y%m%d_%H%M%S)
    fi
    
    if [ -f "../docker/env/env.cex-example" ]; then
        cp ../docker/env/env.cex-example .env
        print_success "Environment dosyası oluşturuldu."
    else
        print_error "../docker/env/env.cex-example dosyası bulunamadı!"
        exit 1
    fi
}

# Güvenlik ayarları
configure_security() {
    print_info "Güvenlik ayarları yapılandırılıyor..."
    
    # Şifreleri güçlendir
    echo ""
    print_warning "PRODUCTION KULLANIMI İÇİN ŞİFRELERİ DEĞİŞTİRİN!"
    echo ""
    
    read -p "PostgreSQL şifresini değiştirmek istiyor musunuz? (y/N): " -n 1 -r
    echo
    if [[ $REPLY =~ ^[Yy]$ ]]; then
        read -s -p "Yeni PostgreSQL şifresi: " POSTGRES_PASSWORD
        echo
        sed -i "s/POSTGRES_PASSWORD=.*/POSTGRES_PASSWORD=$POSTGRES_PASSWORD/" .env
    fi
    
    read -p "Admin şifresini değiştirmek istiyor musunuz? (y/N): " -n 1 -r
    echo
    if [[ $REPLY =~ ^[Yy]$ ]]; then
        read -s -p "Yeni admin şifresi: " ADMIN_PASSWORD
        echo
        sed -i "s/ADMIN_PASSWORD=.*/ADMIN_PASSWORD=$ADMIN_PASSWORD/" .env
    fi
    
    read -p "HSM PIN'ini değiştirmek istiyor musunuz? (y/N): " -n 1 -r
    echo
    if [[ $REPLY =~ ^[Yy]$ ]]; then
        read -s -p "Yeni HSM PIN: " HSM_PIN
        echo
        sed -i "s/HSM_TOKEN_PIN=.*/HSM_TOKEN_PIN=$HSM_PIN/" .env
        sed -i "s/HSM_SO_PIN=.*/HSM_SO_PIN=$HSM_PIN/" .env
    fi
    
    print_success "Güvenlik ayarları tamamlandı."
}

# Gerekli dizinleri oluştur
create_directories() {
    print_info "Gerekli dizinler oluşturuluyor..."
    
    mkdir -p logs/app
    mkdir -p logs/hsm
    mkdir -p backups
    mkdir -p ssl
    mkdir -p monitoring/prometheus
    mkdir -p monitoring/grafana/dashboards
    mkdir -p monitoring/grafana/datasources
    mkdir -p monitoring/logstash/pipeline
    
    print_success "Dizinler oluşturuldu."
}

# Monitoring konfigürasyonu
setup_monitoring() {
    print_info "Monitoring konfigürasyonu hazırlanıyor..."
    
    # Prometheus config
    cat > monitoring/prometheus.yml << 'EOF'
global:
  scrape_interval: 15s
  evaluation_interval: 15s

rule_files:
  # - "first_rules.yml"
  # - "second_rules.yml"

scrape_configs:
  - job_name: 'cex-signature-service'
    static_configs:
      - targets: ['cex-signature-service:8080']
    metrics_path: '/actuator/prometheus'
    scrape_interval: 10s

  - job_name: 'postgres'
    static_configs:
      - targets: ['postgres:5432']
    scrape_interval: 30s
EOF

    # Grafana datasource
    cat > monitoring/grafana/datasources/prometheus.yml << 'EOF'
apiVersion: 1

datasources:
  - name: Prometheus
    type: prometheus
    access: proxy
    url: http://prometheus:9090
    isDefault: true
EOF

    print_success "Monitoring konfigürasyonu tamamlandı."
}

# SSL sertifikaları (self-signed)
setup_ssl() {
    print_info "SSL sertifikaları oluşturuluyor..."
    
    if [ ! -f "ssl/cert.pem" ] || [ ! -f "ssl/key.pem" ]; then
        openssl req -x509 -newkey rsa:4096 -keyout ssl/key.pem -out ssl/cert.pem -days 365 -nodes -subj "/C=TR/ST=Istanbul/L=Istanbul/O=CEX/OU=IT/CN=localhost"
        print_success "Self-signed SSL sertifikaları oluşturuldu."
    else
        print_info "SSL sertifikaları zaten mevcut."
    fi
}

# Docker Compose dosyasını kontrol et
check_compose_file() {
    print_info "Docker Compose dosyası kontrol ediliyor..."
    
    if [ ! -f "../docker/compose/compose.cex-example.yaml" ]; then
        print_error "../docker/compose/compose.cex-example.yaml dosyası bulunamadı!"
        exit 1
    fi
    
    print_success "Docker Compose dosyası mevcut."
}

# Servisleri başlat
start_services() {
    print_info "Servisler başlatılıyor..."
    
    # Temel servisler
    docker compose -f ../docker/compose/compose.cex-example.yaml --env-file .env up -d postgres softhsm
    
    print_info "Veritabanı ve HSM başlatıldı. Signature service başlatılıyor..."
    sleep 10
    
    docker compose -f ../docker/compose/compose.cex-example.yaml --env-file .env up -d cex-signature-service
    
    print_success "Temel servisler başlatıldı."
}

# Monitoring servislerini başlat
start_monitoring() {
    read -p "Monitoring servislerini başlatmak istiyor musunuz? (y/N): " -n 1 -r
    echo
    if [[ $REPLY =~ ^[Yy]$ ]]; then
        print_info "Monitoring servisleri başlatılıyor..."
        docker compose -f ../docker/compose/compose.cex-example.yaml --env-file .env --profile monitoring up -d
        print_success "Monitoring servisleri başlatıldı."
    fi
}

# Health check
health_check() {
    print_info "Servis sağlığı kontrol ediliyor..."
    
    # PostgreSQL kontrolü
    if docker compose -f ../docker/compose/compose.cex-example.yaml --env-file .env exec postgres pg_isready -U cex_user -d cex_signature_db &> /dev/null; then
        print_success "PostgreSQL çalışıyor."
    else
        print_error "PostgreSQL çalışmıyor!"
    fi
    
    # HSM kontrolü
    if docker compose -f ../docker/compose/compose.cex-example.yaml --env-file .env exec softhsm softhsm2-util --show-slots --token CEX_TOKEN &> /dev/null; then
        print_success "SoftHSM çalışıyor."
    else
        print_error "SoftHSM çalışmıyor!"
    fi
    
    # Signature service kontrolü
    sleep 30  # Servisin başlaması için bekle
    if curl -f http://localhost:8080/api/v1/health &> /dev/null; then
        print_success "Signature Service çalışıyor."
    else
        print_error "Signature Service çalışmıyor!"
    fi
}

# Test işlemleri
run_tests() {
    read -p "Test işlemlerini çalıştırmak istiyor musunuz? (y/N): " -n 1 -r
    echo
    if [[ $REPLY =~ ^[Yy]$ ]]; then
        print_info "Test işlemleri çalıştırılıyor..."
        
        # API testleri
        if [ -f "test-api.sh" ]; then
            chmod +x test-api.sh
            ./test-api.sh
        fi
        
        # HSM testleri
        if [ -f "test-hsm.sh" ]; then
            chmod +x test-hsm.sh
            docker exec cex-softhsm bash -c "/test-hsm.sh"
        fi
        
        print_success "Test işlemleri tamamlandı."
    fi
}

# Kullanım bilgileri
show_usage_info() {
    echo ""
    echo -e "${GREEN}🎉 Kurulum tamamlandı!${NC}"
    echo ""
    echo -e "${BLUE}📋 Servis Bilgileri:${NC}"
    echo "  • Signature Service: http://localhost:8080"
    echo "  • PostgreSQL: localhost:5432"
    echo "  • SoftHSM: localhost:8081"
    echo ""
    
    if docker compose -f ../docker/compose/compose.cex-example.yaml ps | grep -q "cex-prometheus"; then
        echo -e "${BLUE}📊 Monitoring:${NC}"
        echo "  • Prometheus: http://localhost:9090"
        echo "  • Grafana: http://localhost:3000 (admin/admin)"
    fi
    
    echo ""
    echo -e "${BLUE}🔧 Yönetim Komutları:${NC}"
    echo "  • Servisleri durdur: docker compose -f ../docker/compose/compose.cex-example.yaml --env-file .env down"
    echo "  • Logları görüntüle: docker compose -f ../docker/compose/compose.cex-example.yaml --env-file .env logs -f"
    echo "  • Servisleri yeniden başlat: docker compose -f ../docker/compose/compose.cex-example.yaml --env-file .env restart"
    echo ""
    echo -e "${BLUE}📚 Dokümantasyon:${NC}"
    echo "  • API Documentation: docs/API_Documentation.md"
    echo "  • Installation Guide: docs/Installation.md"
    echo "  • Postman Collection: docs/postman/"
    echo ""
    echo -e "${YELLOW}⚠️  ÖNEMLİ NOTLAR:${NC}"
    echo "  • Production kullanımı için tüm şifreleri değiştirin"
    echo "  • SSL/TLS sertifikaları ekleyin"
    echo "  • Firewall kuralları yapılandırın"
    echo "  • Monitoring ve alerting ekleyin"
    echo "  • Regular backup alın"
    echo ""
}

# Ana fonksiyon
main() {
    echo -e "${BLUE}🏦 CEX Signature Service Kurulum Scripti${NC}"
    echo ""
    
    # Gereksinimleri kontrol et
    check_requirements
    
    # Environment dosyasını oluştur
    setup_environment
    
    # Güvenlik ayarları
    configure_security
    
    # Dizinleri oluştur
    create_directories
    
    # Monitoring konfigürasyonu
    setup_monitoring
    
    # SSL sertifikaları
    setup_ssl
    
    # Docker Compose dosyasını kontrol et
    check_compose_file
    
    # Servisleri başlat
    start_services
    
    # Monitoring servislerini başlat
    start_monitoring
    
    # Health check
    health_check
    
    # Test işlemleri
    run_tests
    
    # Kullanım bilgileri
    show_usage_info
}

# Script'i çalıştır
main "$@" 