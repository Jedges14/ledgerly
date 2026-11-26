import { HealthStatus } from './components/HealthStatus';
import './App.css';

export default function App() {
  return (
    <main className="app">
      <header>
        <h1>Ledgerly</h1>
        <p className="tagline">Invoices and expenses for small businesses.</p>
      </header>
      <HealthStatus />
    </main>
  );
}
