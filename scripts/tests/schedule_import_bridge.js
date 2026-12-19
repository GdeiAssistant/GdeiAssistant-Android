// Run with node scripts/tests/schedule_import_bridge.js. No network or browser required.
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");

const assets = path.resolve(__dirname, "../../app/src/main/assets");
const read = file => fs.readFileSync(path.join(assets, file), "utf8");
const schools = JSON.parse(read("schedule-import/catalog.json")).schools;
const adapters = schools.flatMap(s => s.adapters);
const demo = adapters.find(a => a.id === "GENERAL_TOOL_01");
const origin = new URL(demo.import_url).origin;
const programs = new Map();
for (const {script} of adapters) {
    programs.set(script, new vm.Script("if (true) {\n" + read("schedule-import/" + script) + "\n}", {filename: script}));
}

let listen;
const page = vm.createContext({
    location: {origin},
    addEventListener(type, callback) { listen = callback; },
    removeEventListener() { listen = null; },
});
page.window = page.top = page;
const install = vm.runInContext(read("schedule-import-bridge.js"), page);
assert.equal(install("https://other.invalid", "test"), false);
assert.equal(listen, undefined);
assert.equal(install(origin, "test"), true);
const saved = [];
let prompts = 0;
let completed = 0;
const port = {
    postMessage(data) {
        if (data === "ready") return;
        const [id, method, json] = data.split("\n");
        const args = JSON.parse(json);
        if (method === "notifyTaskCompletion") { completed++; return; }
        if (method === "showToast") return;
        let result = true;
        let error = null;
        if (method === "showPrompt") {
            result = prompts++ === 0 ? "" : "Sample";
            if (prompts === 2) assert.match(args[1], /\n/);
        } else if (method === "showSingleSelection") {
            result = 0;
        } else if (method.startsWith("save")) {
            if (args[0] === "bad") error = "MALFORMED_JSON";
            else saved.push(method);
        }
        queueMicrotask(() => port.onmessage({data: JSON.stringify([Number(id), error, result])}));
    }
};
listen({data: "wrong", ports: [port]});
assert.equal(page.AndroidBridge, undefined);
listen({data: "test", ports: [port]});
assert.equal(page.AndroidBridge, page.shiguangBridge);
assert.equal(page.AndroidBridgePromise, page.shiguangBridgePromise);
programs.get(demo.script).runInContext(page);
setImmediate(async () => {
    assert.equal(completed, 1);
    assert.equal(prompts, 2);
    assert.deepEqual(saved, ["saveImportedCourses", "savePresetTimeSlots", "saveComboSchedule", "saveCourseConfig"]);
    await assert.rejects(page.AndroidBridgePromise.saveCourseConfig("bad"), /MALFORMED_JSON/);
    console.log(programs.size + " scripts parsed, demo and rejection passed");
});
