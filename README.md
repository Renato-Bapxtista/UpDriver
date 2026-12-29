# UpDriver

**UpDriver** é uma plataforma de gestão financeira e operacional desenvolvida especificamente para motoristas de aplicativos. O objetivo é fornecer controle completo sobre receitas, despesas, custos operacionais e a rentabilidade real do veículo.

## 🚀 O Projeto

O sistema transforma dados de corridas e despesas em informações estratégicas, ajudando o motorista a responder à pergunta fundamental: *Quanto eu realmente estou lucrando após todos os descontos?*

A plataforma permite o acompanhamento em tempo real do desempenho financeiro, auxiliando na identificação de padrões de gastos, otimização de custos e aumento da lucratividade.

## ✨ Principais Funcionalidades

- **Gestão de Perfil:** Cadastro de usuários e múltiplos veículos.
- **Turno de trabalho:** início e fim de jornada com km acumulados por GPS, tempo online, em viagem e pausado, e odômetro conferido no fechamento.
- **Ofertas da plataforma:** leitura da oferta que aparece na tela do Uber/99/inDrive, com semáforo de aceite (R$/km, R$/h e lucro da corrida) antes de você decidir.
- **Controle Operacional:** Registro de odômetro e abastecimentos.
- **Gestão Financeira:** Registro de despesas operacionais, financiamentos e aluguéis, com o custo fixo do veículo dividido entre os motoristas que o usam e desconto das folgas semanais.
- **Inteligência de Dados:** 
    - Dashboard financeiro em tempo real.
    - Relatórios gerenciais e histórico de movimentações.
    - Indicadores de lucro líquido.
    - Análise de custos por quilômetro (km) e por período.
- **Metas:** Controle e acompanhamento de metas financeiras.
- **Dados:** backup em JSON exportável e sincronização entre dois celulares pela rede local, protegida por código de pareamento. Nada é enviado para servidores.

## 📊 Indicadores Calculados

O UpDriver automatiza o cálculo de métricas essenciais:
- Lucro líquido real.
- Custo por quilômetro rodado.
- Custo por hora trabalhada.
- Consumo médio de combustível.
- Rentabilidade operacional.

## 🛠️ Tecnologias

- **Mobile:** Kotlin + Jetpack Compose (Android, `minSdk 26` / `target 35`). App nativo, sem Flutter nem iOS.
- **Backend:** nenhum servidor. Não há API REST nem serviço em nuvem; o app funciona 100% offline.
- **Sincronização:** servidor Ktor embutido na rede local (Wi-Fi), para passar dados entre dois celulares do mesmo motorista. O servidor só fica de pé enquanto a tela *Sincronizar aparelhos* está aberta e visível; o pareamento usa um código de 16 caracteres hexadecimais gerado por `SecureRandom`, a comparação é em tempo constante e oito tentativas erradas a partir do mesmo endereço bloqueiam o dispositivo por 15 minutos. Não há TLS — o tráfego é restrito à LAN.
- **Banco de Dados:** relacional local — Room/SQLite no aparelho, com migrações manuais versionadas.
- **Km da jornada:** GPS do aparelho (FusedLocation) acumulado por etapa — sem viagem, indo buscar, em viagem.
- **Captura de ofertas:** AccessibilityService + OCR on-device (ML Kit Text Recognition). As ofertas e as imagens lidas ficam somente no aparelho e são apagadas depois de 7 dias.
- **Autenticação:** cadastro e login locais. A senha vira PBKDF2-HMAC-SHA256 com 210 000 iterações e salt aleatório por conta; a conferência é em tempo constante e o custo do cálculo roda fora da thread de interface. Contas criadas em versões anteriores continuam entrando e são reescritas em PBKDF2 no primeiro login correto. Não há autenticação de servidor — os dados não saem do dispositivo.
- **Mapa:** osmdroid (tiles OpenStreetMap) para desenhar a rota do turno.

## 🎯 Público-Alvo

Motoristas de aplicativos (Uber, 99, InDrive, etc.) e profissionais autônomos que utilizam o veículo como ferramenta de geração de renda.

---
*UpDriver: Mais controle, mais lucro!*
