import { createHash, randomBytes } from "node:crypto";
import { createInterface } from "node:readline/promises";
import { stdin as input, stdout as output } from "node:process";

function fail(message) {
  console.error(message);
  process.exit(1);
}

function validatePin(pin) {
  if (!/^\d{8}$/.test(pin)) fail("El PIN debe tener exactamente 8 dígitos.");
}

async function main() {
  const index = process.argv.indexOf("--pin");
  let pin;
  if (index >= 0) {
    pin = process.argv[index + 1] ?? "";
  } else {
    const rl = createInterface({ input, output });
    pin = (await rl.question("PIN de 8 dígitos (se mostrará en pantalla): ")).trim();
    rl.close();
  }
  validatePin(pin);
  const hash = createHash("sha256").update(pin).digest("hex");
  const secret = randomBytes(32).toString("hex");
  console.log(`ACCESS_PIN_HASH=${hash}`);
  console.log(`SESSION_SECRET=${secret}`);
}

main().catch((error) => fail(error.message));
