// Run with node scripts/tests/schedule_import_bridge.js. No network or browser required.
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");

const src = path.resolve(__dirname, "../../app/src");
const read = file => fs.readFileSync(path.join(src, file), "utf8");
function programs(root) {
    const {schools} = JSON.parse(read(root + "/catalog.json"));
    return schools.flatMap(school => school.adapters.map(adapter => {
        const code = read(root + "/" + adapter.script);
        return {
            ...adapter,
            program: new vm.Script("if (true) {\n" + code + "\n}", {filename: adapter.script})
        };
    }));
}

const debug = programs("debug/assets/schedule-import");
assert.equal(debug.length, 1);
const [demo] = debug;
assert.equal(demo.id, "GENERAL_TOOL_01");
const origin = new URL(demo.import_url).origin;
const samples = programs("test/resources/schedule-import");
assert.equal(samples.length, 2);

let listen;
const page = vm.createContext({
    location: {origin},
    addEventListener(type, callback) { listen = callback; },
    removeEventListener() { listen = null; },
});
page.window = page.top = page;
const shim = read("main/assets/schedule-import-bridge.js");
const plain = vm.createContext({
    location: {origin: "http://courses.example.edu.cn"},
    addEventListener(type, callback) { this.listener = callback; },
    removeEventListener() { this.listener = null; },
});
plain.window = plain.top = plain;
const installPlain = vm.runInContext(shim, plain);
assert.equal(installPlain("https://courses.example.edu.cn", "secure"), false);
assert.equal(plain.listener, undefined);
assert.equal(installPlain(plain.location.origin, "plain"), true);
const messages = [];
plain.listener({data: "plain", ports: [{postMessage(data) { messages.push(data); }}]});
assert.deepEqual(messages, ["ready"]);
vm.runInContext(read("test/resources/warehouse/resources/SAMPLE/portal.js"), plain);
assert.match(messages[1], /showToast/);

const install = vm.runInContext(shim, page);
assert.equal(install("https://other.invalid", "test"), false);
assert.equal(listen, undefined);
page.top = {};
assert.equal(install(origin, "test"), false);
assert.equal(listen, undefined);
page.top = page;
assert.equal(install(origin, "test"), true);
const toasts = [];
const saved = [];
let prompts = 0;
let completed = 0;
const port = {
    postMessage(data) {
        if (data === "ready") return;
        const [id, method, json] = data.split("\n");
        const args = JSON.parse(json);
        if (method === "notifyTaskCompletion") { completed++; return; }
        if (method === "showToast") { toasts.push(args[0]); return; }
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
for (const sample of samples) sample.program.runInContext(page);
assert.deepEqual(toasts, ["https://courses.example.edu.cn/", "Calendar"]);
demo.program.runInContext(page);
setImmediate(async () => {
    assert.equal(completed, 1);
    assert.equal(prompts, 2);
    assert.deepEqual(saved, ["saveImportedCourses", "savePresetTimeSlots", "saveComboSchedule", "saveCourseConfig"]);
    await assert.rejects(page.AndroidBridgePromise.saveCourseConfig("bad"), /MALFORMED_JSON/);
    console.log("Debug demo, synthetic scripts, frame checks and rejection passed");
});
