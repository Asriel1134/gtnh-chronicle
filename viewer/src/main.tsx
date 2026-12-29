import { createRoot } from 'react-dom/client'
import { ChronicleApp } from './app/ChronicleApp'
import './index.css'
import './atlas-workspace.css'
import './chronicle.css'
createRoot(document.getElementById('root')!).render(<ChronicleApp/>)
