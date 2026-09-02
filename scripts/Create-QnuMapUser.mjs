import { randomBytes, scryptSync } from "node:crypto";
import { promises as fs } from "node:fs";

const [outputPath] = process.argv.slice(2);
const username = process.env.QNU_MAP_USERNAME;
const password = process.env.QNU_MAP_PASSWORD;
const role = process.env.QNU_MAP_ROLE || "admin";
if (!outputPath || !username || !password) throw new Error("Usage: QNU_MAP_USERNAME=... QNU_MAP_PASSWORD=... node scripts/Create-QnuMapUser.mjs <users.json>");

const salt = randomBytes(16).toString("base64url");
const passwordHash = `scrypt$${salt}$${scryptSync(password, salt, 64).toString("hex")}`;
const document = { version: 1, users: [{ id: "admin-huanmeng", username, passwordHash, role }] };
await fs.writeFile(outputPath, `${JSON.stringify(document, null, 2)}\n`, "utf8");
console.log(`Wrote ${role} user configuration to ${outputPath}`);
