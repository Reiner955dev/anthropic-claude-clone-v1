import { StreamingTextResponse } from "ai";

// The original repository included a hard-coded sample response for its
// Claude selector. Keep the demo explicit so the Orbit-branded UI never
// presents placeholder text as a real model answer.
export async function POST() {
  const result = "Orbit está en modo vista previa. La interfaz está preparada, pero todavía falta conectar un modelo de IA real en el servidor. Cuando se configure el proveedor y sus credenciales, podrás conversar con el modelo desde aquí.";
  const responseStream = new ReadableStream({
    start(controller) {
      controller.enqueue(new TextEncoder().encode(result));
      controller.close();
    },
  });
  return new StreamingTextResponse(responseStream);
}
