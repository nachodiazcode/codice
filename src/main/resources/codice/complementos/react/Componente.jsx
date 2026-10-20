import { useState } from "react";

export function Contador({ inicio = 0 }) {
  const [n, setN] = useState(inicio);
  return (
    <button className="rounded bg-amber-700 px-4 py-2 text-white" onClick={() => setN(n + 1)}>
      Llevas {n}
    </button>
  );
}
