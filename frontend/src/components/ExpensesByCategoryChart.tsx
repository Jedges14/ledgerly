import {
  Bar,
  BarChart,
  CartesianGrid,
  LabelList,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import { formatMoney } from '../lib/money';

interface Props {
  data: { category: string; total: string }[];
}

const BAR_SIZE = 20; // <= 24px: thin marks, the rest of the band is air
const ROW_HEIGHT = 36;

/**
 * Single-series horizontal bars (one hue; categories are named on the axis, so no legend).
 * Values are direct-labeled at the bar tip, a tooltip shows the exact amount, and a table view
 * carries the same numbers for screen readers and anyone who prefers it.
 */
export function ExpensesByCategoryChart({ data }: Props) {
  const rows = data.map((d) => ({ category: d.category, total: Number(d.total), label: d.total }));
  const height = Math.max(ROW_HEIGHT * rows.length + 32, 120);

  return (
    <figure className="chart" aria-label="Expenses by category">
      <div className="chart-plot" aria-hidden="true">
        <ResponsiveContainer width="100%" height={height}>
          <BarChart
            data={rows}
            layout="vertical"
            margin={{ top: 4, right: 88, bottom: 4, left: 8 }}
          >
            <CartesianGrid horizontal={false} stroke="var(--grid)" />
            <XAxis
              type="number"
              tickFormatter={(v: number) => `$${v.toLocaleString()}`}
              tick={{ fill: 'var(--muted)', fontSize: 12 }}
              axisLine={false}
              tickLine={false}
            />
            <YAxis
              type="category"
              dataKey="category"
              width={130}
              tick={{ fill: 'var(--text)', fontSize: 13 }}
              axisLine={{ stroke: 'var(--border)' }}
              tickLine={false}
            />
            <Tooltip
              cursor={{ fill: 'var(--hover)' }}
              formatter={(_value, _name, item) => [
                formatMoney(String(item.payload.label)),
                'Spent',
              ]}
              contentStyle={{
                background: 'var(--surface)',
                border: '1px solid var(--border)',
                borderRadius: 6,
                color: 'var(--text)',
              }}
              labelStyle={{ color: 'var(--text)', fontWeight: 600 }}
            />
            <Bar
              dataKey="total"
              fill="var(--series-1)"
              barSize={BAR_SIZE}
              radius={[0, 4, 4, 0]}
              isAnimationActive={false}
            >
              <LabelList
                dataKey="label"
                position="right"
                formatter={(v: unknown) => formatMoney(String(v))}
                style={{ fill: 'var(--text)', fontSize: 12 }}
              />
            </Bar>
          </BarChart>
        </ResponsiveContainer>
      </div>
      <details className="chart-table">
        <summary>Show as table</summary>
        <table className="table">
          <thead>
            <tr>
              <th scope="col">Category</th>
              <th scope="col" className="num">
                Spent
              </th>
            </tr>
          </thead>
          <tbody>
            {data.map((d) => (
              <tr key={d.category}>
                <td>{d.category}</td>
                <td className="num">{formatMoney(d.total)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </figure>
  );
}
