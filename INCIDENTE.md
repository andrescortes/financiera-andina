# Análisis del incidente del 30 de octubre de 2026 — DS-BE-20261119-d6n4

> Estado: análisis completo a partir del extracto de logs/métricas (sección 4.1 del enunciado). La sección 6 dice qué se hizo en el código y qué quedó como mejora pendiente.

## 1. Resumen

Durante la dispersión de nómina de la cuenta empresarial 4401-0004 (4.200 órdenes, 11:00–11:40) el servicio anterior respondió con lentitud (p95 de 310 ms a 10,6 s) a **todos** los clientes durante 39 minutos; después aparecieron cobros duplicados y diferencias con la RCI. Infraestructura lo atribuyó a la RCI; **la evidencia lo descarta**.

## 2. Causa raíz

Cada transferencia de la cuenta 4401-0004:

1. toma un **bloqueo exclusivo sobre la cuenta**;
2. **recalcula el saldo con `SUM` sobre todo el historial** (≈1,9 M filas; 640 ms, y 2,4 s bajo carga);
3. **llama a la RCI (≈410 ms) con el bloqueo y la conexión de BD aún tomados**.

Las órdenes de una misma cuenta quedan serializadas con ~1 s de sección crítica cada una (T-88121 esperó 1050 ms ≈ 640 ms de saldo + 410 ms de RCI de T-88120). Con 4.200 órdenes sobre una cuenta, las esperas crecen (2 ms → 1 s → 4,1 s; 118 y luego 176 bloqueos en espera). Cada transacción en espera **retiene una conexión del pool**; el pool se agota (20/20, cola 37 → 151) y las transferencias de cuentas ajenas (4401-0002, 4401-0006) esperan conexión y el canal las cierra a los 3 s. El `SUM` repetido sobre 1,9 M filas lleva además la CPU de la BD al 93–99 %.

## 3. Evidencia

| Evidencia | Qué demuestra |
|---|---|
| `p95_rci` 410–470 ms durante todo el incidente | La RCI **no** se degradó; p50 ≈ 400 ms y p99 8 s es su comportamiento normal. Solo hay 1 respuesta de 2,1 s y 1 timeout en 40 min. |
| `bloqueo_cuenta espera` 2 ms → 1050 ms → 4120 ms; `bloqueos_en_espera=118/176 recurso=cuenta:4401-0004` | Contención de bloqueo en una sola cuenta. |
| `calculo_saldo filas=1903441 t=640ms`; slowlog `SUM(...) filas_examinadas=1905012 t=2.4s` | El saldo se recalcula escaneando todo el historial; crece con cada movimiento. |
| `plan indice=idx_movimiento_cuenta usado=SI` | El índice **no** resuelve el problema: filtra la cuenta pero examina ~1,9 M filas. Indexar más no sirve; el diseño es el problema. |
| T-88120: bloqueo → saldo 640 ms → RCI 410 ms en secuencia | La llamada externa ocurre dentro de la sección crítica. |
| `pool_bd=20/20 cola_pool=37→151`; `esperando_conexion_pool` en cuentas 0002 y 0006 | Contagio a clientes ajenos a la nómina. |
| 11:20 pool 20 → 40; 11:22 `p95=10,6s cpu_bd=99%` | Ampliar el pool **no ayudó**: más hilos peleando por la misma cuenta y CPU saturada. Se actuó sobre una hipótesis equivocada. |
| 11:41:00 `pool_bd=6/40 p95=350ms` al terminar el lote | La recuperación coincide con el fin del lote sobre 4401-0004, no con cambios en la RCI. |

## 4. Causas del daño financiero (cobros no reconocidos)

| # | Hecho observado | Causa | Resultado |
|---|---|---|---|
| A | 11:05:03 el canal cierra T-88290 (estado local PENDIENTE); 11:05:06 el usuario reintenta y se crea **T-88301** nueva; ambas quedan ACEPTADAS en la RCI (refs …290 y …301) | **Sin idempotencia**: cada reintento es una transferencia nueva y la primera no se cancela. 1.874 solicitudes cerradas y 212 reintentos. | **41 transferencias duplicadas** (mismo cliente, destino y valor en <60 s). |
| B | 11:08:21 timeout del cliente RCI a 1.500 ms (p99 del contrato: 8 s); 11:08:22 reverso local y reenvío con **otra referencia** (…416) | Timeout menor que el p99 de la RCI tratado como fallo definitivo; nueva referencia en vez de reconsultar o reenviar la misma. | …415 quedó ACEPTADA en la RCI con transferencia local REVERSADA: doble pago. Una orden aceptada no se anula por API. |
| C | **9 referencias aceptadas en la RCI sin débito local** | Hipótesis (el extracto no permite demostrarlo): el débito local se revirtió o no se confirmó (cierre del canal / espera de pool) **después** de enviar la orden; no hay registro de la intención antes del envío ni reconciliación de estados. | La cooperativa paga sin cargar al cliente. |
| D | Diferencia neta de -18.430.000 COP; enviadas 4.594 vs aceptadas 4.590 | Efecto acumulado de A, B y C, detectado solo en la conciliación de las 18:00, 6 horas después. | Pérdida y detección tardía. |

## 5. Otros hallazgos

- **Incumplimiento de protección de datos (Ley 1581/2012):** `DEBUG tx=T-88301 rci body={"cuenta_destino":"5502318841","documento_beneficiario":"CC 1020445871",...}` registra cuenta y documento completos de un tercero. En logs solo pueden aparecer los últimos 4 dígitos.
- **Diagnóstico equivocado:** sin métrica de tiempo en bloqueo vs. tiempo en RCI se culpó a la RCI y se ampliaron recursos antes de confirmar la hipótesis.
- **Sin aislamiento (bulkhead):** una cuenta caliente degradó a todos los clientes.

## 6. Qué de la solución impide que se repita

Lo que no está hecho se dice explícitamente en la última columna.

| Causa | Medida en el servicio nuevo | Parte / estado |
|---|---|---|
| `SUM` sobre el historial | Saldo contable y disponible **materializados en la cuenta**, actualizados en la misma transacción que los movimientos (O(1)). El `SUM` queda solo para verificación/conciliación fuera de la ruta crítica. | 1 · hecho |
| Bloqueo largo de la cuenta | Sección crítica mínima: actualización atómica del saldo (p. ej. `UPDATE ... WHERE saldo_disponible >= :valor`) durante milisegundos, sin escaneos. | Hecho |
| RCI llamada con bloqueo y conexión tomados | **Nunca** llamar a la RCI dentro de una transacción de BD: (1) transacción corta que registra la transferencia `PENDIENTE`, sus movimientos y la referencia; (2) se libera la conexión; (3) llamada a la RCI; (4) transacción corta que fija el estado final. | Hecho |
| Reintentos duplican pagos | **Idempotency-Key** única en BD: misma llave y mismo cuerpo (hash) devuelve la transferencia existente; misma llave con cuerpo distinto → 409. | Hecho |
| Timeout corto y nueva referencia | Referencia **persistida y generada una sola vez** por transferencia (≤16 alfanuméricos). Ante timeout o error ambiguo la transferencia queda `PENDIENTE` y se resuelve con `GET /rci/v1/ordenes/{ref}` o reenviando la **misma** referencia (la RCI responde 409 con el resultado original). Nunca se reversa antes de conocer el resultado en la RCI. | Hecho |
| Estados incoherentes | ACEPTADA → `EXITOSA`; RECHAZADA → `RECHAZADA` con reverso de débito y GMF en una sola transacción; 503 (no registró la orden) → reintento seguro o rechazo; un proceso de reconciliación resuelve las `PENDIENTE`. El horario 6:00–20:00 no se modela: un 503 fuera de ventana se trata como no disponible. | Hecho (horario pendiente) |
| Contagio entre clientes | Hecho: la RCI nunca retiene conexiones de BD y el cliente corta a 2 s. Pendiente: ejecutor propio y *circuit breaker*. | Parcial |
| PII en logs | Enmascarado centralizado (últimos 4 dígitos) en logs y respuestas de consulta. | Hecho en logs; las respuestas ya no incluyen datos de terceros |
| Detección tardía | Métricas por etapa (espera de bloqueo, BD, RCI), alerta por `PENDIENTE` envejecidas y auditoría de cada cambio de estado. | Auditoría hecha; métricas y alertas pendientes |

Validación realizada (ver README, sección Medición): prueba de carga ligera sobre `POST /transferencias` con muchas órdenes concurrentes sobre **una sola cuenta** (escenario 4401-0004) con presupuesto p95 ≤ 2 s; pruebas de idempotencia y de resolución de timeouts con el simulador de la RCI.

## 7. Cambios respecto a las Partes 1 y 2

Estado a la fecha (Slices 1 a 4 implementados):

| Ajuste | Parte | Justificación frente al incidente |
|---|---|---|
| Saldo materializado en `cuenta` con débito atómico condicional (`UPDATE ... WHERE saldo_disponible >= monto`) | 1 | Elimina el `SUM` sobre ~1,9 M de movimientos y el bloqueo por cuenta de larga duración. |
| La transferencia `PENDIENTE` se inserta antes de debitar, con índice único sobre `idempotency_key` | 1 | Un reintento o una carrera no genera doble cobro; el perdedor recibe la transferencia original. |
| Hash del cuerpo para detectar llave reutilizada con otro cuerpo (409) | 1 | Distingue reintento legítimo de colisión de llave. |
| Pool/transacción nunca envuelve una llamada a la RCI (implementado, timeout 2 s) | 2 | Evita el agotamiento del pool observado cuando la RCI tardaba. |
| Referencia a la RCI derivada del id de la transferencia (estable en reintentos) | 2 | Evita órdenes duplicadas en la RCI; el 409 de la RCI devuelve el resultado original. |
| Logs sin datos personales (solo últimos 4 dígitos) | 1-2 | Corrige la fuga de PII del log DEBUG. |

Implementado en el Slice 3: conciliación contra `GET /rci/v1/ordenes/{ref}` (D-15) y reverso atómico (D-14). Medición (Slice 4): 1000 POST concurrentes sobre una sola cuenta, p95 883 ms (presupuesto 2 s), sin pérdidas de saldo; detalle en README y DECISIONES.
