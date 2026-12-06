/*
 * The API catalog page: loads the OpenAPI description once, fills in the endpoint and group counts,
 * and hands the same description to Swagger UI.
 */
(() => {
    const root = document.getElementById("swagger-ui");
    if (!root || typeof SwaggerUIBundle === "undefined") {
        return;
    }

    const methods = ["get", "post", "put", "patch", "delete"];

    fetch(root.dataset.spec, { headers: { Accept: "application/json" } })
        .then((response) => {
            if (!response.ok) {
                throw new Error(`OpenAPI description answered ${response.status}`);
            }
            return response.json();
        })
        .then((spec) => {
            const operations = Object.values(spec.paths ?? {})
                .flatMap((item) => methods.filter((method) => item[method]));
            document.getElementById("api-count").textContent = operations.length;
            document.getElementById("api-groups").textContent = (spec.tags ?? []).length;

            root.replaceChildren();
            SwaggerUIBundle({
                spec,
                domNode: root,
                layout: "BaseLayout",
                presets: [SwaggerUIBundle.presets.apis],
                deepLinking: true,
                docExpansion: "list",
                defaultModelsExpandDepth: 0,
                defaultModelExpandDepth: 2,
                displayRequestDuration: true,
                filter: true,
                operationsSorter: "alpha",
                syntaxHighlight: { theme: "monokai" },
            });
        })
        .catch((error) => {
            root.querySelector(".api-docs__loading").textContent =
                `The catalog did not load: ${error.message}. The raw description is at ${root.dataset.spec}.`;
        });
})();
