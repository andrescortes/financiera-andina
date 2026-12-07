# Registro de decisiones — DS-BE-20261119-d6n4

Inicio: 05/12/2026 12:36:52 · Fin de la Parte 1: no la anoté en el momento (trabajé por slices, no por partes) · Fin: 05/12/2026 ~14:15 (el límite era 14:36:52)

> Estado: los cuatro slices están hechos (base y dominio, casos de uso y endpoints, integración con la RCI simulada, y medición).

## Supuestos
| # | Supuesto | Por qué lo asumí | Qué cambiaría si es falso |
|---|---|---|---|
| S-1 | El API gateway ya autentica y `X-Documento-Cliente` es confiable | Lo dice el enunciado (§4.2) | Habría que validar JWT/mTLS dentro del servicio |
| S-2 | El mes del tope del GMF se cuenta en hora de Bogotá | La operación es local | Cambiar la zona en el adaptador de movimientos |
| S-3 | Los valores son pesos enteros | Todos los ejemplos son enteros | Migrar a `NUMERIC(18,2)` |
| S-4 | Un rechazo 422 no se guarda | El contrato no pide historial de rechazos locales | Persistir los intentos si auditoría lo pide |
| S-5 | Cuenta ajena o inexistente: 403 en POST y 404 en GET | Evita que alguien descubra qué cuentas existen | Diferenciar los casos si negocio lo exige |
| S-6 | Entidades destino válidas: 0007, 0013, 0023, 0051 | Son las del enunciado | Leerlas de configuración o de una tabla |

## Decisiones

### D-01 Java 17 en lugar de Java 21
- **Tema:** stack
- **Contexto:** el skill del proyecto habla de Java 21, pero el equipo pidió Java 17.
- **Alternativas consideradas:** Java 21 (trae virtual threads) o Java 17 (LTS y lo que se pidió).
- **Decisión:** Java 17 con Spring Boot 4.2 y Gradle 9.9.3.
- **Por qué:** es un requisito explícito y nada del código necesita funciones de 21.
- **Consecuencias y trade-offs:** sin virtual threads, así que el pool de Hikari y los timeouts hay que dimensionarlos con cuidado.
- **Dónde se ve:** `build.gradle`, README.

### D-02 Clean Architecture con el scaffold de Bancolombia
- **Tema:** arquitectura
- **Contexto:** el enunciado pide separar dominio, casos de uso e infraestructura.
- **Alternativas consideradas:** capas MVC clásicas (rápido, pero mezcla negocio con framework), hexagonal armada a mano (más trabajo y sin validación automática), o el scaffold (`validateStructure` revisa las dependencias).
- **Decisión:** scaffold 5.5.1 con los módulos `model`, `usecase`, `jpa-repository`, `rci-client`, `api-rest` y `app-service`.
- **Por qué:** garantiza que las dependencias apunten siempre al dominio y trae un `ArchitectureTest` que lo comprueba.
- **Consecuencias y trade-offs:** más módulos y más ceremonia, a cambio de que el dominio no conozca HTTP ni JPA.
- **Dónde se ve:** carpetas `domain/`, `infrastructure/` y `applications/`.

### D-03 PostgreSQL en Docker con Flyway
- **Tema:** datos
- **Contexto:** necesito transacciones reales y un entorno que cualquiera pueda levantar igual.
- **Alternativas consideradas:** H2 (otro dialecto, esconde problemas de concurrencia), PostgreSQL instalado en la máquina (no reproducible) o PostgreSQL en docker-compose.
- **Decisión:** `docker-compose.yml` con postgres:16.4, credenciales en `.env` (fuera del repo), migraciones con Flyway y `ddl-auto: validate`.
- **Por qué:** el incidente fue de concurrencia y de consultas, así que hay que probar contra el motor real.
- **Consecuencias y trade-offs:** hace falta Docker para ejecutar y para probar.
- **Dónde se ve:** `docker-compose.yml`, `.env.example`, `V1__esquema.sql`.

### D-04 Spring Data JPA solo en el adaptador
- **Tema:** stack
- **Contexto:** hay que elegir cómo acceder a los datos.
- **Alternativas consideradas:** SQL puro con JdbcClient (control total, más mapeo manual) o JPA (menos código, riesgo de N+1).
- **Decisión:** JPA dentro del adaptador, con `@Modifying` para el débito atómico y `open-in-view: false`.
- **Por qué:** va con el skill del proyecto y las operaciones críticas igual quedan como SQL explícito.
- **Consecuencias y trade-offs:** hay que vigilar las consultas que Hibernate genera.
- **Dónde se ve:** `infrastructure/driven-adapters/jpa-repository`.

### D-05 Saldo materializado y débito atómico condicional
- **Tema:** datos / rendimiento
- **Contexto:** la causa raíz del incidente fue un `SUM` sobre ~1,9 millones de movimientos mientras se mantenía un lock por cuenta (ver INCIDENTE.md).
- **Alternativas consideradas:** hacer el SUM en cada operación (repite el incidente), `SELECT ... FOR UPDATE` más cálculo (lock largo), o guardar el saldo en la cuenta y descontar con `UPDATE ... WHERE saldo_disponible >= ?`.
- **Decisión:** columnas `saldo_contable` y `saldo_disponible` en `cuenta`, que se actualizan en la misma transacción que el movimiento.
- **Por qué:** cada operación cuesta lo mismo sin importar el historial, el lock dura lo que dura un UPDATE y la propia condición evita sobregiros concurrentes.
- **Consecuencias y trade-offs:** el saldo podría desviarse de la suma de movimientos (R-1), así que haría falta un job de conciliación.
- **Dónde se ve:** `CuentaJpaRepository`, `CuentaRepositoryAdapter`.

### D-06 Montos como `long` en pesos
- **Tema:** diseño
- **Contexto:** los ejemplos no tienen decimales.
- **Alternativas consideradas:** `BigDecimal` (flexible pero verboso), `double` (descartado por redondeo) o `long`.
- **Decisión:** `long`, `BIGINT` en la base y GMF redondeado hacia abajo.
- **Por qué:** es simple y exacto mientras no existan centavos.
- **Consecuencias y trade-offs:** si aparecen decimales hay que migrar.
- **Dónde se ve:** `Transferencia`, `GmfCalculator`.

### D-07 GMF en el dominio, con tope mensual para cuentas exentas
- **Tema:** diseño
- **Contexto:** el GMF es 4 por mil y las cuentas exentas no lo pagan hasta 18.330.900 al mes.
- **Alternativas consideradas:** calcularlo en SQL (esconde la regla), en el controlador (mezcla capas) o en una clase pura de dominio.
- **Decisión:** `GmfCalculator` puro; el acumulado del mes lo trae `MovimientoRepository`, y solo se consulta para cuentas exentas.
- **Por qué:** es una regla de negocio y se puede probar sin infraestructura.
- **Consecuencias y trade-offs:** en una cuenta exenta muy activa el acumulado es una agregación mensual (anotado como riesgo R-3).
- **Dónde se ve:** `GmfCalculator`, `CrearTransferenciaUseCase`.

### D-08 Idempotencia con índice único, hash del cuerpo y relectura ante carrera
- **Tema:** patrón
- **Contexto:** la app móvil reintenta y en el incidente hubo 41 cobros duplicados.
- **Alternativas consideradas:** consultar y luego insertar (hay carrera), un lock distribuido (complejo) o insertar primero apoyándose en un índice único.
- **Decisión:** se inserta la transferencia PENDIENTE antes de debitar. Si el índice único falla, se devuelve la transferencia que ganó. Si la misma llave llega con otro cuerpo (otro hash), responde 409.
- **Por qué:** la base de datos es la que de verdad garantiza la unicidad.
- **Consecuencias y trade-offs:** la transacción que pierde la carrera hace rollback.
- **Dónde se ve:** `CrearTransferenciaUseCase`, `TransferenciaRepositoryAdapter.guardar`, `uq_transferencia_idempotency_key`.

### D-09 `UnidadDeTrabajo` como puerto del dominio
- **Tema:** arquitectura
- **Contexto:** el caso de uso necesita atomicidad pero no debe depender de Spring.
- **Alternativas consideradas:** `@Transactional` en el caso de uso (lo ata al framework) o un puerto propio.
- **Decisión:** puerto `UnidadDeTrabajo`, implementado con `TransactionTemplate`.
- **Por qué:** el dominio sigue limpio y permite dejar la llamada a la RCI fuera de la transacción.
- **Consecuencias y trade-offs:** una interfaz más.
- **Dónde se ve:** `UnidadDeTrabajo`, `TransaccionUnidadDeTrabajo`.

### D-10 Errores HTTP que no filtran datos
- **Tema:** seguridad
- **Contexto:** los contratos usan 400, 403, 404, 409 y 422, y hay datos personales de por medio.
- **Alternativas consideradas:** mensajes detallados (ayudan, pero filtran) o mensajes fijos con un código estable.
- **Decisión:** `ManejadorErrores` devuelve `codigo` y `mensaje` fijos. Cuenta ajena e inexistente dan el mismo 403 y nunca se registran documentos ni cuentas completas.
- **Por qué:** evita enumerar cuentas y repetir la fuga de PII del incidente.
- **Consecuencias y trade-offs:** hay menos detalle para depurar.
- **Dónde se ve:** `ManejadorErrores`.

### D-11 Pruebas: fakes manuales, Testcontainers y MockMvc
- **Tema:** pruebas
- **Contexto:** hay que validar reglas de negocio y también SQL real.
- **Alternativas consideradas:** Mockito para todo (frágil), H2 (no se comporta como Postgres) o fakes más Testcontainers.
- **Decisión:** fakes en memoria para los casos de uso, Testcontainers para los adaptadores, MockMvc para los códigos HTTP y WireMock para el cliente de la RCI.
- **Por qué:** el dominio se prueba rápido y la persistencia se prueba contra el motor real.
- **Consecuencias y trade-offs:** las pruebas de integración necesitan Docker y la suite completa tarda un par de minutos.
- **Dónde se ve:** `src/test` de cada módulo.

### D-12 Los rechazos 422 no se guardan
- **Tema:** diseño
- **Contexto:** hay que decidir si un intento rechazado por reglas de negocio deja huella en la base.
- **Alternativas consideradas:** guardar todo rechazo (mejor auditoría, más escritura) o no guardar los rechazos de reglas de negocio.
- **Decisión:** no se guardan. Solo existen transferencias que llegaron a debitar; esas sí se resuelven con la RCI (D-13 a D-15).
- **Por qué:** el contrato no pide historial de intentos fallidos.
- **Consecuencias y trade-offs:** no quedan trazas de intentos rechazados, solo un log sin PII (R-10).
- **Dónde se ve:** `CrearTransferenciaUseCase`.

### D-13 La RCI se llama fuera de toda transacción, con timeout de 2 s
- **Tema:** resiliencia / incidente
- **Contexto:** la RCI tiene un p99 de 8 s y en el incidente esa espera tenía conexiones del pool ocupadas.
- **Alternativas consideradas:** llamar dentro de la transacción del débito, hacerlo asíncrono con una cola, o llamar de forma síncrona después del commit.
- **Decisión:** después de confirmar el débito, llamada síncrona con connect de 500 ms y respuesta de 2 s, sin reintentos en línea.
- **Por qué:** la conexión ya está liberada mientras se espera a la RCI y se respeta el p95 de 2 s.
- **Consecuencias y trade-offs:** si la RCI está lenta el cliente recibe PENDIENTE.
- **Dónde se ve:** `EnviarOrdenRciUseCase`, `RciProperties`.

### D-14 Si la RCI rechaza o responde 503, se reversan valor y GMF de forma atómica
- **Tema:** consistencia de datos
- **Contexto:** si el envío y la conciliación reversan a la vez se devolvería dinero de más.
- **Alternativas consideradas:** reversar y luego marcar, marcar y luego reversar, o bloqueo optimista.
- **Decisión:** en una sola transacción se marca la transferencia como RECHAZADA primero (con bloqueo de la fila, falla si ya no está PENDIENTE) y después se acredita y se registran los movimientos.
- **Por qué:** solo uno de los dos procesos puede cerrar la transferencia.
- **Consecuencias y trade-offs:** el que pierde recibe `TransferenciaYaFinalizadaException` y vuelve a leer el resultado.
- **Dónde se ve:** `TransferenciaRepositoryAdapter.actualizar`, `EnviarOrdenRciUseCase`.

### D-15 Con timeout o respuesta ambigua queda PENDIENTE y se concilia por GET
- **Tema:** integración
- **Contexto:** tras un timeout no sabemos si la RCI recibió la orden, y una orden aceptada no se puede cancelar.
- **Alternativas consideradas:** reversar al primer timeout (podría pagar y devolver a la vez) o reintentar en línea.
- **Decisión:** la transferencia sigue PENDIENTE con los fondos debitados. Cada 30 s se revisan las que llevan más de 30 s: si la RCI responde ACEPTADA queda EXITOSA, si RECHAZADA se reversa, si EN_PROCESO se espera y si la RCI no la conoce (404) se reenvía con la misma referencia, porque la RCI deduplica.
- **Por qué:** así no hay doble pago ni dinero perdido.
- **Consecuencias y trade-offs:** una transferencia ambigua puede tardar cerca de un minuto en resolverse, y un 4xx inesperado se reintenta sin fin (R-11).
- **Dónde se ve:** `ConciliarTransferenciasUseCase`, `ConciliacionScheduler`.

### D-16 Cliente HTTP del JDK, mTLS por configuración y datos personales enmascarados
- **Tema:** seguridad / dependencias
- **Contexto:** la RCI exige mTLS y el enunciado prohíbe certificados en el repositorio y PII en logs.
- **Alternativas consideradas:** el WebClient del scaffold o el `HttpClient` del JDK.
- **Decisión:** `HttpClient` del JDK, sin dependencias extra. Keystore y truststore salen de variables de entorno, los `toString` están enmascarados y los logs solo llevan referencia y estado.
- **Por qué:** control fino de los timeouts y menos dependencias que mantener.
- **Consecuencias y trade-offs:** el documento del beneficiario sigue sin cifrarse en la base (R-6).
- **Dónde se ve:** `RciClientConfig`, `RciHttpClient`, `OrdenRci`.

### D-17 Medición con un script de carga sobre una sola cuenta
- **Tema:** pruebas no funcionales
- **Contexto:** el enunciado pide medir el endpoint más exigido, que es `POST /transferencias` sobre una cuenta caliente.
- **Alternativas consideradas:** JMeter o k6 (más completos, otra instalación) o un script propio en Node.
- **Decisión:** `carga/carga-transferencias.js`, con 1000 POST y 60 en paralelo contra 4401-0004; sale con error si el p95 supera 2 s.
- **Por qué:** no agrega dependencias y reproduce justo el escenario del incidente.
- **Consecuencias y trade-offs:** cliente y servidor comparten máquina, así que los números son orientativos.
- **Dónde se ve:** `carga/`, README (sección Medición).

## Lo que dejé fuera y por qué
- Cifrado en reposo de los datos del beneficiario y el horario de la RCI (6:00 a 20:00): fuera de alcance; un 503 fuera de ventana se trata como "no disponible".
- `GET /cuentas/{numero}/movimientos`: solo está explicado en GUIA-EXTENSION.md.
- Autenticación propia: la hace el gateway.
- Job que compare saldos materializados contra movimientos (R-1).

## Si tuviera más tiempo
- Cifrar en reposo documento y cuenta del beneficiario.
- Limitar los reintentos del conciliador y alertar cuando una transferencia lleve demasiado tiempo PENDIENTE.
- Métricas por endpoint y alertas del pool de conexiones.
- Medir 120 TPS con la carga en otra máquina y una RCI con latencia realista.

## Verificación realizada
**Lo que sí ejecuté**
- `gradlew test` completo en verde (reglas, casos de uso, adaptadores con Testcontainers, endpoints, 13 pruebas de contrato del cliente RCI con WireMock, `ArchitectureTest` y pitest).
- App con Postgres y RCI simulada en Docker, probada con curl: cuenta normal EXITOSA; 9000000001 a 03 RECHAZADA con el saldo restaurado; 9000000004 (503) RECHAZADA por `RCI_NO_DISPONIBLE` con el saldo restaurado; 9000000005 (lenta) y 9000000006 (conexión cortada) PENDIENTE y luego EXITOSA gracias a la conciliación. También reintento idéntico, llave con otro cuerpo (409), cuenta ajena (403) y fondos insuficientes (422). Los logs no tienen PII.
- Carga: `node carga/carga-transferencias.js 1000 60`, todo 201 EXITOSA, ~97 TPS, p50 587 ms, p95 883 ms, p99 1053 ms. El saldo bajó exactamente 1000 × (1000 + GMF de 4).

**Lo que no ejecuté**
- 120 TPS ni una RCI con p99 de 8 s (el simulador responde rápido y cliente y servidor comparten máquina).
- mTLS real.
- El reverso tras conciliar una orden RECHAZADA contra el simulador; solo lo cubren pruebas unitarias.
