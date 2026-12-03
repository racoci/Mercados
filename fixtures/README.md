# Fixtures Reais de NFC-e (SEFAZ-SP)

Arquivos HTML reais obtidos a partir das consultas públicas oficiais da SEFAZ SP via QR Code, utilizados diretamente como base de testes automatizados de regressão para o parser do aplicativo.

## Mapeamento das URLs e Arquivos

### 1. J L DAOLIO & CIA LTDA — 6 itens (R$ 39,85)
- **Arquivo:** `35261143460336000905653180000481401000885816.html` (e `app/src/test/resources/fixtures/nfce_sp_48140.html`)
- **Chave de Acesso:** `35261143460336000905653180000481401000885816`
- **Número:** `48140` | **Série:** `318` | **Protocolo:** `13526007875282748`
- **Data de Emissão:** `15/11/2026 11:44:20`
- **URL do QR Code:**
  ```text
  https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=35261143460336000905653180000481401000885816|2|1|1|5b7f5a0058b2e9ab9fbcee8677d92950f356fd73
  ```

---

### 2. J L DAOLIO & CIA LTDA — 1 item (R$ 12,56)
- **Arquivo:** `35261143460336000905653180000481631000886043.html` (e `app/src/test/resources/fixtures/nfce_sp_48163.html`)
- **Chave de Acesso:** `35261143460336000905653180000481631000886043`
- **Número:** `48163` | **Série:** `318` | **Protocolo:** `13526007878332253`
- **Data de Emissão:** `15/11/2026 13:09:07`
- **Item:** `LEITE FERM YAKULT MOR` (Código `748988`)
- **URL do QR Code:**
  ```text
  https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=35261143460336000905653180000481631000886043|2|1|1|f509bcca65c359f232e7a2c5f0aeb15cb739d154
  ```

---

### 3. VITALLE EMPORIO NATURAL LTDA — 9 itens (R$ 183,87)
- **Arquivo:** `35261248124369000132650010000750811937839314.html` (e `app/src/test/resources/fixtures/nfce_sp_75081.html`)
- **Chave de Acesso:** `35261248124369000132650010000750811937839314`
- **Número:** `75081` | **Série:** `1` | **Protocolo:** `13526008333429232`
- **Data de Emissão:** `02/12/2026 19:49:58`
- **Itens:** Camomila Nacional, Alfazema Flor, Maca Peruana, Sopa Low Carb, Cravo em Grão, etc.
- **URL do QR Code:**
  ```text
  https://www.nfce.fazenda.sp.gov.br/qrcode?p=35261248124369000132650010000750811937839314|3|1
  ```

---

## Como Executar os Testes Automatizados com as Fixtures

Para rodar a suite de testes no terminal:

```bash
./gradlew testDebugUnitTest --tests "com.mercados.app.RealReceiptsRegressionTest"
```
