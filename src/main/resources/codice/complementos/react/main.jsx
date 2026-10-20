import { createRoot } from "react-dom/client";
import { Contador } from "./Componente";

createRoot(document.getElementById("root")).render(<Contador inicio={1} />);
