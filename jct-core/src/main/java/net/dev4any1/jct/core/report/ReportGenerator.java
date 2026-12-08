package net.dev4any1.jct.core.report;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.TreeMap;
import java.util.stream.Stream;

import net.dev4any1.jct.core.Benchmark;

/**
 * Builds a self-contained HTML report (inline SVG, no external assets) from the
 * {@code *.properties} files written by {@link Benchmark#write}.
 *
 * <p>
 * Usage: {@code ReportGenerator <resultsDir> <output.html>}
 */
public final class ReportGenerator {

	/** One transport at one payload size. */
	record Row(Properties p) {
		String id() {
			return p.getProperty("id");
		}

		String name() {
			return p.getProperty("name");
		}

		String description() {
			return p.getProperty("description");
		}

		int payload() {
			return Integer.parseInt(p.getProperty("payload"));
		}

		long[] pct() {
			String[] s = p.getProperty("latency.percentiles").split(",");
			long[] v = new long[s.length];
			for (int i = 0; i < s.length; i++) {
				v[i] = Long.parseLong(s[i]);
			}
			return v;
		}

		/** Latency in µs at a percentile from {@link Benchmark#PERCENTILES}. */
		double us(double percentile) {
			for (int i = 0; i < Benchmark.PERCENTILES.length; i++) {
				if (Benchmark.PERCENTILES[i] == percentile) {
					return pct()[i] / 1e3;
				}
			}
			throw new IllegalArgumentException("Percentile not recorded: " + percentile);
		}

		double meanUs() {
			return Long.parseLong(p.getProperty("latency.mean.ns")) / 1e3;
		}

		double tput1() {
			return Double.parseDouble(p.getProperty("latency.throughput"));
		}

		double tputN() {
			return Double.parseDouble(p.getProperty("concurrent.throughput"));
		}

		double concP50Us() {
			return Long.parseLong(p.getProperty("concurrent.p50.ns")) / 1e3;
		}

		double concP99Us() {
			return Long.parseLong(p.getProperty("concurrent.p99.ns")) / 1e3;
		}
	}

	private ReportGenerator() {
	}

	public static void main(String[] args) throws IOException {
		Path dir = Path.of(args.length > 0 ? args[0] : "target/jct-results");
		Path out = Path.of(args.length > 1 ? args[1] : "target/jct-report.html");
		List<Row> rows = load(dir);
		Files.createDirectories(out.toAbsolutePath().getParent());
		Files.writeString(out, render(rows), StandardCharsets.UTF_8);
		System.out.println("[JCT] HTML report (" + rows.size() + " results): " + out.toAbsolutePath().toUri());
	}

	static List<Row> load(Path dir) throws IOException {
		List<Row> rows = new ArrayList<>();
		if (!Files.isDirectory(dir)) {
			return rows;
		}
		try (Stream<Path> files = Files.list(dir)) {
			for (Path f : files.filter(f -> f.toString().endsWith(".properties")).sorted().toList()) {
				Properties p = new Properties();
				try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
					p.load(r);
				}
				rows.add(new Row(p));
			}
		}
		return rows;
	}

	// ------------------------------------------------------------------ rendering

	static String render(List<Row> rows) {
		StringBuilder h = new StringBuilder(64 * 1024);
		h.append("""
				<!DOCTYPE html>
				<html lang="en">
				<head>
				<meta charset="utf-8">
				<meta name="viewport" content="width=device-width, initial-scale=1">
				<title>JCT transport benchmark</title>
				<style>
				""").append(CSS).append("""
				</style>
				</head>
				<body class="viz-root">
				<main>
				<header>
				<h1>Java communication transports: request/reply benchmark</h1>
				""");
		if (rows.isEmpty()) {
			h.append("<p>No results found. Run <code>mvn clean package</code> (tests must not be skipped).</p>");
			return h.append("</header></main></body></html>").toString();
		}
		Properties env = rows.get(0).p();
		h.append("<p class=\"meta\">")
				.append(esc(env.getProperty("env.java"))).append(" · ").append(esc(env.getProperty("env.os")))
				.append(" · ").append(esc(env.getProperty("env.cpus"))).append(" CPUs · ")
				.append(esc(env.getProperty("timestamp"))).append("</p>\n");
		h.append("<p class=\"method\">Every transport runs the same JUnit test in its own JVM. Client and server run "
				+ "in that JVM and talk over loopback (or a memory-mapped file). <b>Latency</b>: one client, "
				+ "sequential round trips, ")
				.append(esc(env.getProperty("warmup"))).append(" warm-up calls, then ")
				.append(esc(env.getProperty("iterations")))
				.append(" timed calls (System.nanoTime per call). <b>Throughput</b>: ")
				.append(esc(env.getProperty("clients")))
				.append(" concurrent clients, one connection each, ").append(esc(env.getProperty("iterations")))
				.append(" calls each. Every reply is checked byte for byte against its request.</p>\n</header>\n");

		TreeMap<Integer, List<Row>> bySize = new TreeMap<>();
		for (Row r : rows) {
			bySize.computeIfAbsent(r.payload(), k -> new ArrayList<>()).add(r);
		}
		for (var e : bySize.entrySet()) {
			List<Row> list = new ArrayList<>(e.getValue());
			list.sort(Comparator.comparingDouble(r -> r.us(50)));
			int size = e.getKey();
			String clients = env.getProperty("clients");
			h.append("<section>\n<h2>").append(size).append("-byte payload</h2>\n");
			latencyChart(h, list, size);
			latencyTable(h, list);
			throughputChart(h, list, size, clients);
			throughputTable(h, list, clients);
			h.append("</section>\n");
		}
		transports(h, rows);
		h.append("<div id=\"tip\" role=\"tooltip\" hidden><strong></strong><span></span></div>\n");
		h.append("<script>").append(JS).append("</script>\n</main>\n</body>\n</html>\n");
		return h.toString();
	}

	// Dumbbell on a log axis: p50 -> p99 -> p99.9 per transport. Log is right for latency
	// (values span decades) and is legitimate for dots, unlike bars.
	private static void latencyChart(StringBuilder h, List<Row> list, int size) {
		int labelW = 190, plotW = 620, rowH = 30, top = 34, bottom = 34;
		int width = labelW + plotW + 20, height = top + rowH * list.size() + bottom;
		double min = list.stream().mapToDouble(r -> r.us(50)).min().orElse(1);
		double max = list.stream().mapToDouble(r -> r.us(99.9)).max().orElse(10);
		double lo = Math.pow(10, Math.floor(Math.log10(Math.max(0.1, min))));
		double hi = Math.pow(10, Math.ceil(Math.log10(max)));
		java.util.function.DoubleUnaryOperator x = v -> labelW
				+ (Math.log10(Math.max(v, lo)) - Math.log10(lo)) / (Math.log10(hi) - Math.log10(lo)) * plotW;

		h.append("<figure>\n<figcaption>Round-trip latency, single client, sorted by median. "
				+ "Log scale, µs, lower is better.</figcaption>\n");
		legend(h, new String[] { "p50", "p99", "p99.9" }, new String[] { "s1", "s2", "s3" }, "dot");
		h.append("<svg viewBox=\"0 0 ").append(width).append(' ').append(height)
				.append("\" role=\"img\" aria-label=\"Latency percentiles by transport, ").append(size)
				.append(" bytes\">\n");
		logGrid(h, x, lo, hi, plotW, top, height - bottom, "µs", width, false);
		for (int i = 0; i < list.size(); i++) {
			Row r = list.get(i);
			int cy = top + i * rowH + rowH / 2;
			double x50 = x.applyAsDouble(r.us(50)), x99 = x.applyAsDouble(r.us(99)), x999 = x.applyAsDouble(r.us(99.9));
			String tip = r.name() + "|p50 " + fmtUs(r.us(50)) + " µs · p99 " + fmtUs(r.us(99)) + " µs · p99.9 "
					+ fmtUs(r.us(99.9)) + " µs · max " + fmtUs(r.us(100)) + " µs";
			h.append("<g class=\"row\" tabindex=\"0\" data-tip=\"").append(esc(tip)).append("\">");
			h.append(String.format(Locale.ROOT,
					"<rect class=\"hit\" x=\"0\" y=\"%d\" width=\"%d\" height=\"%d\"/>", cy - rowH / 2, width, rowH));
			h.append(String.format(Locale.ROOT, "<text class=\"label\" x=\"%d\" y=\"%d\" text-anchor=\"end\">%s</text>",
					labelW - 12, cy + 4, esc(r.name())));
			h.append(String.format(Locale.ROOT, "<line class=\"stem\" x1=\"%.1f\" x2=\"%.1f\" y1=\"%d\" y2=\"%d\"/>",
					x50, x999, cy, cy));
			h.append(String.format(Locale.ROOT, "<circle class=\"s3\" cx=\"%.1f\" cy=\"%d\" r=\"5\"/>", x999, cy));
			h.append(String.format(Locale.ROOT, "<circle class=\"s2\" cx=\"%.1f\" cy=\"%d\" r=\"5\"/>", x99, cy));
			h.append(String.format(Locale.ROOT, "<circle class=\"s1\" cx=\"%.1f\" cy=\"%d\" r=\"5\"/>", x50, cy));
			// direct label: the median, left of its dot
			h.append(String.format(Locale.ROOT,
					"<text class=\"value\" x=\"%.1f\" y=\"%d\" text-anchor=\"end\">%s</text>", x50 - 9, cy + 4,
					fmtUs(r.us(50))));
			h.append("</g>\n");
		}
		h.append("</svg>\n</figure>\n");
	}

	// Same dot form on a log axis: shared memory is ~100x faster than sockets, which would
	// flatten every other transport on a linear bar chart.
	private static void throughputChart(StringBuilder h, List<Row> list, int size, String clients) {
		List<Row> sorted = new ArrayList<>(list);
		sorted.sort(Comparator.comparingDouble(Row::tputN).reversed());
		int labelW = 190, plotW = 620, rowH = 30, top = 34, bottom = 34;
		int width = labelW + plotW + 60, height = top + rowH * sorted.size() + bottom;
		double min = sorted.stream().mapToDouble(r -> Math.min(r.tput1(), r.tputN())).min().orElse(1);
		double max = sorted.stream().mapToDouble(r -> Math.max(r.tput1(), r.tputN())).max().orElse(10);
		double lo = Math.pow(10, Math.floor(Math.log10(Math.max(1, min))));
		double hi = Math.pow(10, Math.ceil(Math.log10(max)));
		java.util.function.DoubleUnaryOperator x = v -> labelW
				+ (Math.log10(Math.max(v, lo)) - Math.log10(lo)) / (Math.log10(hi) - Math.log10(lo)) * plotW;

		h.append("<figure>\n<figcaption>Throughput, round trips per second, sorted by the ").append(esc(clients))
				.append("-client result. Log scale, higher is better.</figcaption>\n");
		legend(h, new String[] { "1 client", clients + " clients" }, new String[] { "s1", "s2" }, "dot");
		h.append("<svg viewBox=\"0 0 ").append(width).append(' ').append(height)
				.append("\" role=\"img\" aria-label=\"Throughput by transport, ").append(size).append(" bytes\">\n");
		logGrid(h, x, lo, hi, plotW, top, height - bottom, "msg/s", width, true);
		for (int i = 0; i < sorted.size(); i++) {
			Row r = sorted.get(i);
			int cy = top + i * rowH + rowH / 2;
			double x1 = x.applyAsDouble(r.tput1()), xn = x.applyAsDouble(r.tputN());
			String tip = r.name() + "|1 client " + fmtCount(r.tput1()) + " msg/s · " + clients + " clients "
					+ fmtCount(r.tputN()) + " msg/s (p50 " + fmtUs(r.concP50Us()) + " µs, p99 " + fmtUs(r.concP99Us())
					+ " µs)";
			h.append("<g class=\"row\" tabindex=\"0\" data-tip=\"").append(esc(tip)).append("\">");
			h.append(String.format(Locale.ROOT, "<rect class=\"hit\" x=\"0\" y=\"%d\" width=\"%d\" height=\"%d\"/>",
					cy - rowH / 2, width, rowH));
			h.append(String.format(Locale.ROOT, "<text class=\"label\" x=\"%d\" y=\"%d\" text-anchor=\"end\">%s</text>",
					labelW - 12, cy + 4, esc(r.name())));
			h.append(String.format(Locale.ROOT, "<line class=\"stem\" x1=\"%.1f\" x2=\"%.1f\" y1=\"%d\" y2=\"%d\"/>",
					Math.min(x1, xn), Math.max(x1, xn), cy, cy));
			h.append(String.format(Locale.ROOT, "<circle class=\"s1\" cx=\"%.1f\" cy=\"%d\" r=\"5\"/>", x1, cy));
			h.append(String.format(Locale.ROOT, "<circle class=\"s2\" cx=\"%.1f\" cy=\"%d\" r=\"5\"/>", xn, cy));
			h.append(String.format(Locale.ROOT, "<text class=\"value\" x=\"%.1f\" y=\"%d\">%s</text>",
					Math.max(x1, xn) + 9, cy + 4, fmtCount(r.tputN())));
			h.append("</g>\n");
		}
		h.append("</svg>\n</figure>\n");
	}

	/** Decade gridlines (plus 2x/5x when there is room), tick labels, and the unit at top right. */
	private static void logGrid(StringBuilder h, java.util.function.DoubleUnaryOperator x, double lo, double hi,
			int plotW, int top, int base, String unit, int width, boolean counts) {
		boolean roomy = plotW / (Math.log10(hi) - Math.log10(lo)) > 160;
		for (double d = lo; d <= hi * 1.0001; d *= 10) {
			for (int m : new int[] { 1, 2, 5 }) {
				double v = d * m;
				if (v > hi * 1.0001) {
					break;
				}
				double gx = x.applyAsDouble(v);
				h.append(String.format(Locale.ROOT, "<line class=\"%s\" x1=\"%.1f\" x2=\"%.1f\" y1=\"%d\" y2=\"%d\"/>",
						m == 1 ? "grid" : "grid minor", gx, gx, top - 6, base + 4));
				if (m == 1 || roomy) {
					h.append(String.format(Locale.ROOT,
							"<text class=\"axis\" x=\"%.1f\" y=\"%d\" text-anchor=\"middle\">%s</text>", gx, base + 20,
							counts ? fmtCount(v) : fmtTick(v)));
				}
			}
		}
		h.append(String.format(Locale.ROOT, "<text class=\"axis\" x=\"%.1f\" y=\"%d\" text-anchor=\"end\">%s</text>",
				x.applyAsDouble(hi), top - 12, unit));
	}

	private static void legend(StringBuilder h, String[] names, String[] classes, String shape) {
		h.append("<div class=\"legend\">");
		for (int i = 0; i < names.length; i++) {
			h.append("<span><svg width=\"14\" height=\"14\" aria-hidden=\"true\">")
					.append("dot".equals(shape) ? "<circle class=\"" + classes[i] + "\" cx=\"7\" cy=\"7\" r=\"5\"/>"
							: "<rect class=\"" + classes[i] + "\" x=\"1\" y=\"3\" width=\"12\" height=\"8\" rx=\"2\"/>")
					.append("</svg>").append(esc(names[i])).append("</span>");
		}
		h.append("</div>\n");
	}

	private static void latencyTable(StringBuilder h, List<Row> list) {
		h.append("<details><summary>Latency table (µs)</summary>\n<table>\n<thead><tr><th>Transport</th>"
				+ "<th>min</th><th>mean</th><th>p50</th><th>p90</th><th>p99</th><th>p99.9</th><th>p99.99</th><th>max</th>"
				+ "</tr></thead>\n<tbody>\n");
		for (Row r : list) {
			h.append("<tr><th>").append(esc(r.name())).append("</th>");
			for (double v : new double[] { r.us(0), r.meanUs(), r.us(50), r.us(90), r.us(99), r.us(99.9), r.us(99.99),
					r.us(100) }) {
				h.append("<td>").append(fmtUs(v)).append("</td>");
			}
			h.append("</tr>\n");
		}
		h.append("</tbody></table></details>\n");
	}

	private static void throughputTable(StringBuilder h, List<Row> list, String clients) {
		h.append("<details><summary>Throughput table</summary>\n<table>\n<thead><tr><th>Transport</th>"
				+ "<th>1 client msg/s</th><th>").append(esc(clients)).append(" clients msg/s</th><th>scaling</th>")
				.append("<th>").append(esc(clients)).append("-client p50 µs</th><th>").append(esc(clients))
				.append("-client p99 µs</th></tr></thead>\n<tbody>\n");
		List<Row> sorted = new ArrayList<>(list);
		sorted.sort(Comparator.comparingDouble(Row::tputN).reversed());
		for (Row r : sorted) {
			h.append("<tr><th>").append(esc(r.name())).append("</th><td>").append(fmtCount(r.tput1()))
					.append("</td><td>").append(fmtCount(r.tputN())).append("</td><td>")
					.append(String.format(Locale.ROOT, "%.1f×", r.tputN() / r.tput1())).append("</td><td>")
					.append(fmtUs(r.concP50Us())).append("</td><td>").append(fmtUs(r.concP99Us()))
					.append("</td></tr>\n");
		}
		h.append("</tbody></table></details>\n");
	}

	private static void transports(StringBuilder h, List<Row> rows) {
		h.append("<section>\n<h2>What each transport does</h2>\n<dl class=\"transports\">\n");
		rows.stream().collect(java.util.stream.Collectors.toMap(Row::id, r -> r, (a, b) -> a, TreeMap::new)).values()
				.stream().sorted(Comparator.comparing(Row::name)).forEach(r -> h.append("<dt>").append(esc(r.name()))
						.append(" <code>").append(esc(r.id())).append("</code></dt><dd>")
						.append(esc(r.description())).append("</dd>\n"));
		h.append("</dl>\n<p class=\"note\">Numbers are for this machine and run only. In-JVM loopback hides "
				+ "real network costs, so use them to compare transports, not to predict production latency.</p>\n"
				+ "</section>\n");
	}

	// ------------------------------------------------------------------ helpers

	static String fmtUs(double us) {
		if (us >= 1000) {
			return String.format(Locale.ROOT, "%,.0f", us);
		}
		if (us >= 100) {
			return String.format(Locale.ROOT, "%.0f", us);
		}
		if (us >= 10) {
			return String.format(Locale.ROOT, "%.1f", us);
		}
		return String.format(Locale.ROOT, "%.2f", us);
	}

	/** Axis tick: 0.1, 1, 10, 1,000 (no trailing zeros). */
	static String fmtTick(double v) {
		return v >= 1000 ? String.format(Locale.ROOT, "%,.0f", v)
				: new java.math.BigDecimal(v).round(new java.math.MathContext(3)).stripTrailingZeros().toPlainString();
	}

	static String fmtCount(double v) {
		if (v >= 1e6) {
			return new java.math.BigDecimal(v / 1e6).round(new java.math.MathContext(3)).stripTrailingZeros().toPlainString() + "M";
		}
		if (v >= 1e3) {
			return String.format(Locale.ROOT, "%.0fk", v / 1e3);
		}
		return String.format(Locale.ROOT, "%.0f", v);
	}

	static double niceStep(double raw) {
		double mag = Math.pow(10, Math.floor(Math.log10(raw)));
		double n = raw / mag;
		return (n <= 1 ? 1 : n <= 2 ? 2 : n <= 5 ? 5 : 10) * mag;
	}

	static String esc(String s) {
		if (s == null) {
			return "";
		}
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
				.replace("'", "&#39;");
	}

	private static final String CSS = """
			.viz-root {
			  color-scheme: light;
			  --surface-1: #ffffff; --surface-2: #f6f6f4;
			  --text-primary: #191919; --text-secondary: #666666;
			  --grid: #e6e6e3; --grid-minor: #f0f0ee; --stem: #c9c9c5;
			  --s1: #257de0; --s2: #f47230; --s3: #00b894;
			}
			@media (prefers-color-scheme: dark) {
			  :root:where(:not([data-theme="light"])) .viz-root {
			    color-scheme: dark;
			    --surface-1: #191919; --surface-2: #222220;
			    --text-primary: #efefef; --text-secondary: #9c9c9c;
			    --grid: #333331; --grid-minor: #282826; --stem: #4a4a47;
			    --s1: #338ced; --s2: #e76624; --s3: #00a888;
			  }
			}
			:root[data-theme="dark"] .viz-root {
			  color-scheme: dark;
			  --surface-1: #191919; --surface-2: #222220;
			  --text-primary: #efefef; --text-secondary: #9c9c9c;
			  --grid: #333331; --grid-minor: #282826; --stem: #4a4a47;
			  --s1: #338ced; --s2: #e76624; --s3: #00a888;
			}
			* { box-sizing: border-box; }
			body { margin: 0; background: var(--surface-1); color: var(--text-primary);
			  font: 14px/1.5 system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; }
			main { max-width: 960px; margin: 0 auto; padding: 32px 24px 64px; }
			h1 { font-size: 22px; margin: 0 0 4px; }
			h2 { font-size: 17px; margin: 40px 0 8px; padding-top: 16px; border-top: 1px solid var(--grid); }
			.meta, .note, figcaption, .legend, summary { color: var(--text-secondary); }
			.method { max-width: 75ch; }
			figure { margin: 16px 0 4px; }
			figcaption { margin-bottom: 6px; }
			svg { display: block; width: 100%; height: auto; overflow: visible; }
			.legend { display: flex; gap: 16px; margin: 0 0 4px; font-size: 13px; }
			.legend span { display: inline-flex; align-items: center; gap: 6px; }
			.s1 { fill: var(--s1); } .s2 { fill: var(--s2); } .s3 { fill: var(--s3); }
			circle.s1, circle.s2, circle.s3 { stroke: var(--surface-1); stroke-width: 2; }
			.grid { stroke: var(--grid); stroke-width: 1; } .grid.minor { stroke: var(--grid-minor); }
			.stem { stroke: var(--stem); stroke-width: 2; }
			.axis { fill: var(--text-secondary); font-size: 11px; }
			.label { fill: var(--text-primary); font-size: 13px; }
			.value { fill: var(--text-secondary); font-size: 11px; font-variant-numeric: tabular-nums; }
			.hit { fill: transparent; }
			.row:hover .hit, .row:focus .hit { fill: var(--surface-2); }
			.row:focus { outline: none; }
			.row:focus-visible .hit { stroke: var(--text-secondary); stroke-dasharray: 2 2; }
			details { margin: 4px 0 20px; }
			summary { cursor: pointer; font-size: 13px; }
			table { border-collapse: collapse; width: 100%; margin-top: 8px; font-size: 13px;
			  font-variant-numeric: tabular-nums; }
			th, td { padding: 4px 8px; border-bottom: 1px solid var(--grid); text-align: right; }
			th:first-child { text-align: left; font-weight: 500; }
			thead th { color: var(--text-secondary); font-weight: 500; }
			dl.transports dt { font-weight: 600; margin-top: 10px; }
			dl.transports dd { margin: 2px 0 0; color: var(--text-secondary); }
			code { font-size: 12px; color: var(--text-secondary); }
			#tip { position: fixed; pointer-events: none; z-index: 10; background: var(--surface-1);
			  border: 1px solid var(--grid); border-radius: 6px; padding: 6px 10px; font-size: 12px;
			  box-shadow: 0 2px 8px rgba(0,0,0,.12); max-width: 360px; }
			#tip strong { display: block; color: var(--text-primary); font-variant-numeric: tabular-nums; }
			#tip span { color: var(--text-secondary); }
			""";

	// Tooltip: values lead, name follows; text set via textContent only.
	private static final String JS = """
			(() => {
			  const tip = document.getElementById('tip');
			  const [val, name] = [tip.querySelector('strong'), tip.querySelector('span')];
			  const show = (g, x, y) => {
			    const [n, v] = g.dataset.tip.split('|');
			    val.textContent = v; name.textContent = n; tip.hidden = false;
			    const r = tip.getBoundingClientRect();
			    tip.style.left = Math.min(x + 14, innerWidth - r.width - 8) + 'px';
			    tip.style.top = Math.max(8, y - r.height - 10) + 'px';
			  };
			  document.querySelectorAll('.row').forEach(g => {
			    g.addEventListener('pointermove', e => show(g, e.clientX, e.clientY));
			    g.addEventListener('pointerleave', () => tip.hidden = true);
			    g.addEventListener('focus', () => { const r = g.getBoundingClientRect(); show(g, r.left + r.width / 2, r.top); });
			    g.addEventListener('blur', () => tip.hidden = true);
			  });
			})();
			""";
}
