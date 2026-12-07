# Servicio de transferencias — Cooperativa Financiera Andina

Servicio de transferencias interbancarias con Clean Architecture (scaffold Bancolombia 5.5.1), Java 17, Spring Boot 4.2, Spring Data JPA, PostgreSQL (Docker) y Flyway. La RCI se simula con WireMock (contenedor Docker).

## Estado
| Slice | Alcance | Estado |
|---|---|---|
| 1 | Base de datos y dominio | Hecho |
| 2 | Casos de uso y endpoints | Hecho |
| 3 | Integración con la RCI (WireMock) | Hecho |
| 4 | Medición (p95 de `POST /transferencias`) | Hecho |

## Requisitos
Java 17, Docker Desktop. Gradle se usa vía wrapper.

## Instalar y ejecutar
```powershell
copy .env.example .env          # ajusta DB_USER y DB_PASSWORD (el .env no se versiona)
docker compose up -d            # PostgreSQL 16.4 y simulador RCI (WireMock, :8089)
# Cargar variables del .env en la sesión y arrancar con datos de ejemplo:
$env:SPRING_PROFILES_ACTIVE = "seed"
.\gradlew.bat :app-service:bootRun
```
Sin el perfil `seed` solo se aplica el esquema (`V1`); con `seed` se cargan además los datos de ejemplo del enunciado (`V100`).

## Probar (un solo comando)
```powershell
.\gradlew.bat test
```
Requiere Docker (las pruebas de integración usan Testcontainers; tardan ~2 min). Incluye pruebas unitarias del dominio y casos de uso, ITs de adaptadores JPA, pruebas MockMvc de los endpoints, `validateStructure` y `ArchitectureTest`.

## API
Encabezado `X-Documento-Cliente` obligatorio en todos.
- `POST /transferencias` (+ `Idempotency-Key`): 201 con la transferencia; 400, 403, 409, 422.
- `GET /transferencias/{id}`: 200 o 404.
- `GET /cuentas/{numero}/saldo`: 200 o 404.

```powershell
curl.exe -H "X-Documento-Cliente: CC 1017224590" http://localhost:8080/cuentas/4401-0002/saldo
```

## Integración con la RCI (simulada)
`RCI_BASE_URL` (por defecto `http://localhost:8089`). Para mTLS real: `RCI_KEYSTORE_PATH/PASSWORD` y `RCI_TRUSTSTORE_PATH/PASSWORD` (PKCS12, fuera del repo). La conciliación de transferencias PENDIENTE corre cada 30 s (`rci.conciliacion.intervalo-ms`).

El escenario se elige por `cuenta_destino`:

| Cuenta destino | Respuesta RCI | Resultado |
|---|---|---|
| cualquier otra | ACEPTADA | EXITOSA |
| 9000000001 / 02 / 03 | R01 / R02 / R03 | RECHAZADA + reverso (valor + GMF) |
| 9000000004 | 503 | RECHAZADA `RCI_NO_DISPONIBLE` + reverso |
| 9000000005 | 8 s de demora | PENDIENTE; el cliente corta a 2 s y la conciliación la resuelve |
| 9000000006 | conexión cortada | PENDIENTE; resuelta por conciliación |

Verificado con curl (ver DECISIONES.md, «Verificación realizada»).

## Arquitectura
`domain/model` (entidades, reglas, puertos) ← `domain/usecase` ← `infrastructure/driven-adapters/jpa-repository`, `rci-client` y `infrastructure/entry-points/api-rest` ← `applications/app-service`.

## Medición
Carga ligera sobre una sola cuenta caliente (4401-0004), con app, Postgres y simulador RCI locales:
```powershell
node carga/carga-transferencias.js 1000 60     # total, concurrencia
```
Resultado (05/12/2026): 1000 POST, 60 en paralelo, todos 201 EXITOSA, ~97 TPS, p50 587 ms, p95 883 ms, p99 1053 ms; presupuesto p95 ≤ 2 s cumplido. Límites: misma máquina para cliente y servidor, RCI simulada rápida, no se llegó a medir los 120 TPS. El script sale con código 1 si el p95 supera el presupuesto.

## Documentación
`DECISIONES.md`, `INCIDENTE.md`, `RIESGOS.md`, `GUIA-EXTENSION.md`.

## Cómo explicarlo en la sustentación
1. **Qué pasó en el incidente:** cada transferencia de la cuenta de nómina bloqueaba la cuenta, recalculaba el saldo sumando ~1,9 millones de filas y encima llamaba a la RCI sin soltar la conexión. El pool se agotó y arrastró a clientes que no tenían nada que ver. La RCI no fue la culpable (su p95 se mantuvo en ~430 ms). Detalle en `INCIDENTE.md`.
2. **Qué cambié:** el saldo vive en la cuenta y se descuenta con un solo `UPDATE` condicional; la RCI se llama fuera de la transacción con timeout de 2 s; la idempotencia la garantiza un índice único.
3. **Qué pasa cuando la RCI falla:** rechazo o 503 devuelven el dinero (valor y GMF) en una sola transacción; si hay timeout, la transferencia queda PENDIENTE y un proceso la resuelve preguntando a la RCI, nunca reversando a ciegas.
4. **Cómo lo comprobé:** pruebas unitarias, de integración con Postgres real, de contrato con WireMock y una carga de 1000 POST sobre una sola cuenta (p95 883 ms).
5. **Qué falta y lo digo de frente:** cifrado en reposo de datos del beneficiario, horario de la RCI, probar 120 TPS y mTLS real. Están en `RIESGOS.md` y en el final de `DECISIONES.md`.
