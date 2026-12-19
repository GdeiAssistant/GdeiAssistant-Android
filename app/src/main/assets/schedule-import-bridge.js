// Evaluated only in the main frame. Native transfers a port to this exact origin.
(function install(origin, tag) {
    if (window !== window.top || window.location.origin !== origin) return false;

    function connect(event) {
        if (event.data !== tag || event.ports.length !== 1) return;
        window.removeEventListener("message", connect);
        const port = event.ports[0];
        const pending = new Map();
        let next = 0;
        port.onmessage = event => {
            const [id, error, result] = JSON.parse(event.data);
            const promise = pending.get(id);
            if (!promise) return;
            pending.delete(id);
            if (error) promise.reject(new Error(error));
            else promise.resolve(result);
        };

        function send(id, method, args) {
            const data = JSON.stringify(args);
            if (data.length > 524288) throw new Error("TOO_LARGE");
            port.postMessage(id + "\n" + method + "\n" + data);
        }

        function call(method, args) {
            return new Promise((resolve, reject) => {
                const id = ++next;
                send(id, method, args);
                pending.set(id, {resolve, reject});
            });
        }

        const sync = {
            showToast(...args) { send(0, "showToast", args); },
            notifyTaskCompletion(...args) { send(0, "notifyTaskCompletion", args); }
        };
        const asyncApi = {
            async showPrompt(title, tip, initial, validator) {
                let hint = tip;
                for (;;) {
                    const input = await call("showPrompt", [title, hint, initial, validator]);
                    if (input === null || !validator) return input;
                    const error = window[validator](input);
                    if (error === false) return input;
                    if (typeof error !== "string") throw new Error("INVALID_ARGUMENT");
                    hint = tip + "\n" + error;
                    initial = input;
                }
            }
        };
        for (const method of ["showAlert", "showSingleSelection", "saveImportedCourses",
                              "savePresetTimeSlots", "saveCourseConfig", "saveComboSchedule"]) {
            asyncApi[method] = (...args) => call(method, args);
        }
        window.AndroidBridge = window.shiguangBridge = sync;
        window.AndroidBridgePromise = window.shiguangBridgePromise = asyncApi;
        Object.defineProperty(sync, "documentTag", {value: tag});
        port.postMessage("ready");
    }
    window.addEventListener("message", connect);
    return true;
})
