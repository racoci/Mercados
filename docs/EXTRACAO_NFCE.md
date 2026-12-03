# Documentação Técnica: Extração e Processamento de Dados de NFC-e Paulista

Este documento descreve detalhadamente a arquitetura, os protocolos de rede, as regras fiscais da SEFAZ-SP, os algoritmos de parsing e as camadas de persistência implementadas no aplicativo **Mercados** para extrair todos os dados fiscais e analíticos de Notas Fiscais de Consumidor Eletrônica (NFC-e, modelo 65).

---

## 1. O Ecossistema da NFC-e e o Desafio Técnico da SEFAZ-SP

### 1.1 Modelo 65 (NFC-e) vs. Modelo 55 (NF-e Mercantil)
Na legislação fiscal brasileira (Ajuste SINIEF 19/16 e Nota Técnica 2014.002):
- **NF-e (Modelo 55):** Documento mercantil entre pessoas jurídicas (B2B) ou de vendas interestaduais. A SEFAZ disponibiliza o Web Service nacional `NFeDistribuicaoDFe`, permitindo que destinatários com Certificado Digital ICP-Brasil baixem o arquivo XML estruturado completo.
- **NFC-e (Modelo 65):** Cupom fiscal de varejo ao consumidor final (B2C). **A SEFAZ não disponibiliza Web Service para download público do XML da NFC-e apenas com a chave de acesso**. Se uma chave de modelo 65 for consultada no Web Service de distribuição de DF-e, a Fazenda retorna a **`Rejeição 618: Chave de acesso inválida (modelo diferente de 55)`**.

### 1.2 O Propósito Legal do QR Code
O *Manual de Padrões Técnicos do DANFE NFC-e e QR Code* (ENCAT/CONFAZ) estabelece que o QR Code impresso no cupom físico tem a finalidade de direcionar o smartphone do consumidor para a **página web pública de consulta resumida** mantida pela Secretaria da Fazenda do estado emissor:
```text
https://www.nfce.fazenda.sp.gov.br/NFCeConsultaPublica/Paginas/ConsultaQRCode.aspx?p=CHAVE_44|VERSAO|AMBIENTE|...
```
A extração automatizada de dados via parsing do HTML entregue pela SEFAZ é, portanto, o método universal e legalmente viável para aplicativos de consumo pessoal operarem sem exigir Certificados Digitais pagos dos usuários.

---

## 2. As Duas Camadas de Exibição da SEFAZ-SP

O portal da SEFAZ de São Paulo entrega os dados da NFC-e em dois modos distintos de renderização:

```
┌────────────────────────────────────────────────────────────────────────┐
│                   LEITURA DO QR CODE DA NFC-E                          │
└───────────────────────────────────┬────────────────────────────────────┘
                                    │
               ┌────────────────────┴────────────────────┐
               ▼                                         ▼
   [ MODO 1: CONSULTA RESUMIDA ]            [ MODO 2: VISUALIZAÇÃO EM ABAS ]
   • Endpoint móvel rápido                  • Endpoint desktop completo
   • Sem WAF agressivo / Sem CAPTCHA        • Disparado por postback ASP.NET
   • Dados essenciais do cupom              • Dados fiscais aprofundados
   ┌─────────────────────────────┐          ┌────────────────────────────┐
   │ - Chave de acesso (44 díg)  │          │ - Código NCM (8 dígitos)   │
   │ - Protocolo e Data/Hora     │          │ - Código CEST (7 dígitos)  │
   │ - Razão Social e CNPJ       │          │ - Código CFOP (4 dígitos)  │
   │ - Itens: Nome, Cód. Interno │          │ - Código EAN / GTIN-13     │
   │ - Quantidade e Unidade      │          │ - Inscrição Estadual (IE)  │
   │ - Preço Unitário e Total    │          │ - ICMS CST/CSOSN detalhado │
   │ - Total e Forma Pagamento   │          │ - IBS / CBS (Reforma Trib) │
   │ - Tributos Lei 12.741/2012  │          │ - PIS e COFINS do produto  │
   └─────────────────────────────┘          └────────────────────────────┘
```

---

## 3. Mapeamento Detalhado da Extração: Modo 1 (Consulta Resumida)

A consulta resumida é carregada pelo `NfceApiService` via requisição HTTP GET à URL do QR Code. O parser `HtmlReceiptParser.kt` aplica seletores CSS estritos do Jsoup combinados com expressões regulares defensivas:

### 3.1 Identificação da Nota e Emitente
| Campo | Seletor CSS / Regex no HTML | Exemplo Extraído | Tratamento Realizado |
|---|---|---|---|
| **Chave de Acesso** | `.chave` ou regex `\b([0-9]{44})\b` | `3526 1248 1243 6900...` | Remove espaços e pontuações, valida comprimento exato de 44 dígitos numéricos. |
| **Razão Social** | `.txtTopo, #conteudo h3, .empresa` | `VITALLE EMPORIO NATURAL LTDA` | Limpeza de quebras de linha e espaços múltiplos. |
| **CNPJ** | Regex `CNPJ:\s*([\d\./-]+)` | `48.124.369/0001-32` | Extração do formato com máscara e armazenamento limpo. |
| **Endereço** | `.text` após CNPJ | `Rua do Vaticano , 30... Americana , SP` | Extração do endereço do estabelecimento. |
| **Número da Nota** | Regex `Número(?:\s*NFC-e)?[:\s]+([\d\.]+)` | `75081` (ou `000.048.163`) | Remove pontos de milhar e zeros à esquerda desnecessários. |
| **Série** | Regex `Série[:\s]+(\d+)` | `1` ou `318` | Isolamento do número da série emissora. |
| **Data/Hora Emissão** | Regex `Emissão:\s*(\d{2}/\d{2}/\d{4}\s+\d{2}:\d{2}:\d{2})` | `02/12/2026 19:49:58` | Preserva data e hora para indexação cronológica. |
| **Protocolo Autorização** | `strong:contains(Protocolo)` ou regex `Protocolo de Autorização:\s*(\d+)` | `13526008333429232` | Captura o número do protocolo oficial concedido pelo fisco. |
| **Ambiente** | Regex `Ambiente de\s+([A-Za-zçãõ]+)` | `Produção` | Identifica se a emissão é válida em Produção ou Homologação. |
| **Versão XML** | Regex `Versão XML:\s*([\d\.]+)` | `4.00` | Versão do leiaute de emissão da NF-e/NFC-e. |

### 3.2 Tabela de Itens Comprados (`table#tabResult`)
Na consulta da SEFAZ-SP, os produtos ficam dentro da tabela com id `tabResult`. O parser itera por cada `tr` utilizando seletores específicos:

```html
<table id="tabResult">
  <tr id="Item + 1">
    <td>
      <span class="txtTit">CAMOMILA NACIONAL</span>
      <span class="RCod">(Código: 137)</span>
      <span class="Rqtd"><strong>Qtde.:</strong>0,074</span>
      <span class="RUN"><strong>UN: </strong>KG</span>
      <span class="RvlUnit"><strong>Vl. Unit.:</strong> 99</span>
    </td>
    <td class="txtTit noWrap">Vl. Total<br><span class="valor">7,33</span></td>
  </tr>
</table>
```

- **Nome do Produto (`.txtTit`):** Extraído e sanitizado. Se houver fallback por texto, linhas contendo `DOCUMENTO AUXILIAR` ou `CNPJ:` são descartadas para evitar contaminação do nome do primeiro item.
- **Código do Produto (`.RCod`):** O texto original vem como `(Código: 137)`. A regex `Código:\s*([^\s\)]+)` extrai puramente `137`, impedindo que a palavra "Código" seja concatenada aos dígitos.
- **Quantidade (`.Rqtd`):** O elemento contém `<strong>Qtde.:</strong>0,074`. O prefixo `Qtde.:` é removido e as vírgulas são convertidas para pontos decimais (`0.074`).
- **Unidade Comercial (`.RUN`):** O texto contém `<strong>UN: </strong>KG`. O prefixo `UN:` é removido e a unidade é normalizada em maiúsculo (`KG`, `UN`, `L`, etc.).
- **Valor Unitário (`.RvlUnit`):** O prefixo `Vl. Unit.:` é removido e o valor decimal é convertido (`99.00`).
- **Valor Total do Item (`.valor`):** Convertido de moeda brasileira (`7,33`) para centavos inteiros (`733L`) a fim de evitar imprecisões de ponto flutuante.

### 3.3 Totais, Tributos e Pagamento (`#totalNota`)
- **Quantidade Total de Itens:** Extraído de `#linhaTotal .totalNumb` ou pelo count de linhas da tabela.
- **Valor Total da Nota:** Extraído de `Valor a pagar R$` e armazenado em centavos (`18387L` = R$ 183,87).
- **Tributos Totais Incidentes (Lei 12.741/2012):** Extraído da seção de transparência tributária (`R$ 60,36` = `6036L`), discriminando federais e estaduais quando presentes.
- **Forma de Pagamento:** Extraído da seção `#linhaForma` / `#linhaTotal label.tx` (`Cartão de Crédito`, `Dinheiro`, `PIX`, etc.).

---

## 4. Mapeamento Detalhado da Extração: Modo 2 (Visualização em Abas Completas)

### 4.1 Mecanismo de Postback e Transição
Quando a página da SEFAZ é aberta com User-Agent de Desktop, o formulário ASP.NET inclui o botão:
```html
<input type="button" id="btnVisualizarAbas" value="Visualizar em Abas" onclick="javascript:__doPostBack('btnVisualizarAbas','')" />
```
Ao acionar esse botão, o navegador envia um `POST` transmitindo os campos de estado `__VIEWSTATE` e `__EVENTTARGET=btnVisualizarAbas`.

O servidor da Fazenda entrega a página completa (`ConsultaPublica.aspx`). **Nenhuma chamada AJAX adicional é necessária**, pois todas as 9 abas (`NFe`, `Emitente`, `Destinatário`, `Produtos / Serviços`, `Totais`, `Transporte`, `Cobrança`, `Inf. Adicionais`) já vêm no DOM do mesmo HTML.

### 4.2 Campos Fiscais Avançados Extraídos em Abas
A função `extractItemsFromFullTabs()` do parser processa o contêiner `#Conteudo_pnlNFe_tabProdServ` / `#Prod` e extrai os campos analíticos ausentes no cupom resumido:

| Dado Fiscal | Identificador no DOM da SEFAZ | Exemplo Real | Importância no Aplicativo |
|---|---|---|---|
| **Código EAN (GTIN)** | `span:contains(Código EAN Comercial)` | `7891156076260` | **Identificador Global Universal.** Permite ao comparador de preços saber que o "LEITE FERMENTADO YAKULT 80G" do Mercado A é exatamente o mesmo produto do Mercado B, independente de como o operador cadastrou o nome na loja. |
| **Código NCM** | `span:contains(Código NCM)` | `04039000` | Nomenclatura Comum do Mercosul. Permite categorização tributária e agrupamento estatístico de produtos da mesma família. |
| **Código CEST** | `span:contains(Código CEST)` | `1702100` | Código Especificador da Substituição Tributária. |
| **CFOP** | `span:contains(CFOP)` | `5405` | Código Fiscal de Operações e Prestações (indica revenda com substituição tributária no estado). |
| **Tributação do ICMS** | `span:contains(Tributação do ICMS)` | `CST 60` | Identifica a regra do imposto estadual (tributado integralmente, isento, com redução ou ST). |
| **Reforma Tributária** | `span:contains(IBS)` e `span:contains(CBS)` | `IBS 0,0400` / `CBS 0,3600` | Alíquotas e valores do novo sistema de tributação sobre o consumo (IBS e CBS). |
| **PIS e COFINS** | Nós `.pis` e `.cofins` | CST, Base e Alíquota | Tributos federais do produto. |

---

## 5. Como as Informações São Processadas e Armazenadas

### 5.1 Separação de Responsabilidades (Fiscal vs. Catálogo vs. Analítico)
O aplicativo adota a arquitetura de segregação de domínio:

```
┌────────────────────────────────────────────────────────┐
│                   DOMÍNIO FISCAL (IMUTÁVEL)            │
│  ReceiptEntity, ReceiptItemEntity, ItemTaxEntity       │
│  • Preserva fidelidade absoluta à nota original        │
│  • Guarda o snapshot exatamente como o mercado emitiu  │
└──────────────────────────┬─────────────────────────────┘
                           │ Normalização e Matching
                           ▼
┌────────────────────────────────────────────────────────┐
│                   DOMÍNIO DE CATÁLOGO                  │
│  ProductEntity, ProductAliasEntity, UnitEntity         │
│  • Unifica produtos idênticos sob um registro canônico │
│  • Associa aliases reversíveis sem alterar a nota      │
└──────────────────────────┬─────────────────────────────┘
                           │ Cálculo em Milionésimos
                           ▼
┌────────────────────────────────────────────────────────┐
│                   DOMÍNIO ANALÍTICO                    │
│  PriceObservationEntity                                │
│  • Preço normalizado por unidade-base (R$/kg, R$/L)   │
│  • Histórico mensal, volatilidade e menores preços     │
└────────────────────────────────────────────────────────┘
```

### 5.2 Precisão Monetária e Normalização Dimensional
- **Totais fiscais:** Armazenados como `Long` em centavos (`totalDocumentMinor = 18387L` para R$ 183,87).
- **Quantidades e Preços de origem:** Preservados como `String` decimal no banco e manipulados com `BigDecimal` no domínio (`java.math.BigDecimal`), garantindo zero erro de arredondamento IEEE 754.
- **Normalização Dimensional (`UnitNormalizer`):**
  - Produtos comprados em gramas (`0,074 KG` ou `74 g`) são convertidos para a unidade canônica dimensional de massa (`kg` com `0.074`).
  - Líquidos em `ml` são convertidos para `L`.
- **Preço por Unidade-Base em Micros (`PriceNormalizer`):**
  $$P_{\text{base}} = \left(\frac{\text{totalMinor} \times 10^4}{\text{normalizedQuantity}}\right) \quad [\text{escala de } 10^6 \text{ micros}]$$
  Exemplo: 74 g de Camomila por R$ 7,33 $\rightarrow$ $99.054.054$ micros $\rightarrow$ R$ 99,05 / kg.

---

## 6. Onde e Como Acessar Todas as Informações na Interface do App

Na tela **`ReceiptDetailScreen`**, as informações estão organizadas em três abas especializadas:

### 6.1 Aba 1: "Itens & Compra"
- **Valor Total Pago:** Em destaque no card superior com forma de pagamento e total de impostos.
- **Identificação do Estabelecimento:** Nome fantasia, razão social, CNPJ e data/hora da emissão.
- **Filtro Rápido:** Campo de busca para filtrar itens pelo nome ou código da loja em notas extensas.
- **Cartões dos Produtos:**
  - Numeração do item (`#1`, `#2`...).
  - Nome do produto limpo sem vazamento de cabeçalho fiscal.
  - Badges de quantidade e unidade (`0.074 KG`), multiplicador (`x R$ 99`) e código da loja (`• Cód: 137`).
  - **Chips de Abas:** Quando enriquecido, o item exibe chips coloridos:
    - Chip Terciário (Roxo): `NCM 04039000`
    - Chip Secundário (Verde/Azul): `EAN 7891156076260`
    - Rótulo Outline: `CFOP 5405`
- **Ficha Fiscal do Produto:** Ao tocar em qualquer cartão de produto, abre o modal detalhando todos os identificadores globais (EAN, NCM, CEST, CFOP), quantidades e o detalhamento tributário do item (ICMS, IBS, CBS).

### 6.2 Aba 2: "Dados Fiscais"
- **Chave de Acesso Oficial (44 dígitos):** Formatada em blocos de 4 dígitos com botão de cópia com 1 toque.
- **Card Enriquecimento de Abas:** Botão **"Obter Dados Completos em Abas"** para consultar a versão desktop com NCM e EAN via WebView com injeção de script.
- **Tabela de Identificação do Documento:** Modelo (65 NFC-e), Número, Série, Protocolo de Autorização, Ambiente (Produção) e Versão do XML.
- **Consumidor Identificado:** CPF e Nome quando informados.
- **Resumo de Classificações Fiscais:** Lista consolidada de todos os NCMs únicos da compra, CFOPs operados e contagem de itens com código de barras EAN/GTIN global.
- **Origem da Leitura & URL do QR Code:** Exibe a URL original completa da SEFAZ com botões para "Abrir no Navegador" e "Copiar URL".

### 6.3 Aba 3: "HTML Salvo"
- **Metadados do Arquivo Físico:** Exibe o nome do arquivo salvo no armazenamento (`/storage/emulated/0/Android/data/com.mercados.app/files/nfc_html/nfce_<CHAVE>.html`), o tamanho em KB e a data de captura.
- **Ações Rápidas:** Botões para **"Copiar HTML"** e **"Compartilhar Arquivo"** (via `FileProvider` do Android).
- **Segmented Control:**
  - **Página Web:** Componente `WebView` nativo renderizando a página original da SEFAZ com estilos oficiais, zoom e rolagem.
  - **Código-Fonte:** Editor com tipografia monoespaçada exibindo todas as tags HTML e scripts com rolagem bidirecional (vertical e horizontal).

---

## 7. Garantia de Qualidade e Prova de Integridade por Hashes SHA-256

Para certificar que **100% dos dados fiscais do HTML original são capturados e nada é perdido**, o projeto conta com uma suite de testes automatizados com fixtures reais da SEFAZ-SP (`RealReceiptsRegressionTest` e `HtmlParsingRoundtripTest`):

1. **Teste de Roundtrip e Hashes Idênticos:**
   $$\text{HTML Original} \xrightarrow{\text{Parse}} \text{ParsedNfce}_1 \xrightarrow{\text{Render Canônico}} \text{HTML}_1 \xrightarrow{\text{Parse}} \text{ParsedNfce}_2 \xrightarrow{\text{Render Canônico}} \text{HTML}_2$$
   - **Asserção de Integridade:** $\text{SHA256}(\text{HTML}_1) \equiv \text{SHA256}(\text{HTML}_2)$ (comprovando matematicamente a idempotência da extração).
2. **Cobertura Semântica Total:**
   O teste varre o texto do HTML original e valida que todos os números de protocolo, CNPJs, códigos, chaves e nomes de produtos estão integralmente contidos no objeto estruturado.
