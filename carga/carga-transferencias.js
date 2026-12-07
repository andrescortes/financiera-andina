// Carga ligera sobre POST /transferencias, todas contra una sola cuenta caliente (4401-0004).
// Uso: node carga/carga-transferencias.js [total=600] [concurrencia=40] [url=http://localhost:8080]
const { randomUUID } = require("crypto");

const total = Number(process.argv[2] || 600);
const concurrencia = Number(process.argv[3] || 40);
const base = process.argv[4] || "http://localhost:8080";
const DOCUMENTO = "NIT 890305118-4";
const PRESUPUESTO_P95_MS = 2000;

const cuerpo = JSON.stringify({
  cuenta_origen: "4401-0004", entidad_destino: "0051", cuenta_destino: "5502318841",
  tipo_cuenta_destino: "CORRIENTE", documento_beneficiario: "CC 1020445871",
  nombre_beneficiario: "Camila Duarte", valor: 1000,
});

const latencias = [];
const estados = {};
let siguiente = 0;

async function trabajador() {
  while (siguiente++ < total) {
    const t0 = performance.now();
    let clave;
    try {
      const r = await fetch(`${base}/transferencias`, {
        method: "POST",
        headers: { "Content-Type": "application/json", "Idempotency-Key": randomUUID(), "X-Documento-Cliente": DOCUMENTO },
        body: cuerpo,
      });
      const json = await r.json().catch(() => ({}));
      clave = `${r.status}/${json.estado || json.codigo || "?"}`;
    } catch (e) {
      clave = "ERROR_RED";
    }
    latencias.push(performance.now() - t0);
    estados[clave] = (estados[clave] || 0) + 1;
  }
}

function percentil(ordenado, p) {
  return ordenado[Math.min(ordenado.length - 1, Math.ceil((p / 100) * ordenado.length) - 1)];
}

(async () => {
  const inicio = performance.now();
  await Promise.all(Array.from({ length: concurrencia }, trabajador));
  const seg = (performance.now() - inicio) / 1000;
  latencias.sort((a, b) => a - b);
  const p95 = percentil(latencias, 95);
  console.log(JSON.stringify({
    total, concurrencia, duracion_s: +seg.toFixed(2), tps: +(total / seg).toFixed(1),
    p50_ms: +percentil(latencias, 50).toFixed(0), p95_ms: +p95.toFixed(0),
    p99_ms: +percentil(latencias, 99).toFixed(0), max_ms: +latencias[latencias.length - 1].toFixed(0),
    estados,
  }, null, 2));
  console.log(p95 <= PRESUPUESTO_P95_MS ? "PRESUPUESTO OK (p95 <= 2000 ms)" : "PRESUPUESTO EXCEDIDO");
  process.exit(p95 <= PRESUPUESTO_P95_MS ? 0 : 1);
})();
