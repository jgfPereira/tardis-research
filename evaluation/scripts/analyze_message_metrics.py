import argparse
import glob
import os
import pickle
from collections import defaultdict
from statistics import mean, stdev

import matplotlib.pyplot as plt
import matplotlib.ticker as mticker
import numpy as np
import pandas as pd
import seaborn as sns


def analyze_message_metrics(directory):
    files = glob.glob(f"{directory}/message_metrics_*.csv")
    if not files:
        raise FileNotFoundError(f"No message_metrics_*.csv files found in {directory}")

    dfs = [pd.read_csv(f) for f in files]
    df = pd.concat(dfs, ignore_index=True)

    df['timestamp'] = pd.to_numeric(df['timestamp'], errors='coerce')
    n_before = len(df)
    df = df.dropna(subset=['timestamp'])
    dropped = n_before - len(df)
    if dropped:
        print(f"Warning: dropped {dropped} rows with invalid timestamps")
    df['timestamp'] = df['timestamp'].astype(int)

    df['hopCount'] = pd.to_numeric(df.get('hopCount', 0), errors='coerce').fillna(0).astype(int)

    nodes = set(df['localhost'].unique())
    n_nodes = len(nodes)

    messages = defaultdict(lambda: {'origin': None, 'sent': None, 'receivers': []})
    for _, row in df.iterrows():
        mid = row['msgId']
        if row['direction'] == 'SENT' and row['hopCount'] == 0:
            prev_sent = messages[mid]['sent']
            if (prev_sent is None) or (row['timestamp'] < prev_sent):
                messages[mid]['sent'] = int(row['timestamp'])
                messages[mid]['origin'] = row['origin']
        if row['direction'] == 'RECEIVED':
            messages[mid]['receivers'].append((row['localhost'], int(row['timestamp']), int(row['hopCount'])))

    total_messages = len(messages)
    undelivered = 0
    duplicate_receptions = 0
    delivery_ratios = []
    propagation_times = []
    hop_counts = []
    hop_counts_per_message = []
    fanouts = []
    propagation_curves = []
    messages_missing_sent = 0

    for mid, info in messages.items():
        sent_time = info['sent']
        receivers = info['receivers']
        if not receivers:
            undelivered += 1
            continue

        seen = defaultdict(list)
        for node, ts, hop in receivers:
            seen[node].append((ts, hop))

        # Duplicates
        for node, entries in seen.items():
            if len(entries) > 1:
                duplicate_receptions += (len(entries) - 1)

        unique_receivers = set(seen.keys())

        origin = info['origin']
        origin_is_local_node = (origin is not None) and (origin in nodes)
        total_targets = n_nodes - 1 if origin_is_local_node else n_nodes
        if total_targets <= 0:
            total_targets = 1

        recipients_excl_origin = set(unique_receivers)
        if origin_is_local_node and origin in recipients_excl_origin:
            recipients_excl_origin.remove(origin)

        # Delivery ratio
        delivery_ratio = len(recipients_excl_origin) / total_targets
        delivery_ratios.append(delivery_ratio)

        earliest_per_node = []
        for node, entries in seen.items():
            earliest_ts, earliest_hop = min(entries, key=lambda x: x[0])
            earliest_per_node.append((node, int(earliest_ts), int(earliest_hop)))

        # Hop counts per reception
        for node, ts, hop in earliest_per_node:
            hop_counts.append(hop)

        # Max hop count per message
        hop_values_excl_origin = [hop for node, ts, hop in earliest_per_node if
                                  not (origin_is_local_node and node == origin)]
        if not hop_values_excl_origin:
            hop_values_excl_origin = [hop for _, _, hop in earliest_per_node]
        max_hop = max(hop_values_excl_origin) if hop_values_excl_origin else 0
        hop_counts_per_message.append(max_hop)

        # Fanout: number of other nodes that received
        fanouts.append(len(recipients_excl_origin))

        if sent_time is None:
            messages_missing_sent += 1
            continue

        # Propagation time
        delays = []
        for node, ts, hop in earliest_per_node:
            if origin_is_local_node and node == origin:
                continue
            delays.append(int(ts) - int(sent_time))

        if delays:
            max_delay = max(delays)
            propagation_times.append(max_delay)

        # Propagation curve
        times_sorted = sorted([int(ts) - int(sent_time) for node, ts, hop in earliest_per_node if
                               not (origin_is_local_node and node == origin)])
        if times_sorted:
            denom = total_targets if total_targets > 0 else 1
            curve = []
            for i, t in enumerate(times_sorted, start=1):
                frac = i / denom
                curve.append((t, frac))
            propagation_curves.append(curve)

    # Messages sent and received per node
    sent_per_node = df[(df['direction'] == "SENT") & (df['hopCount'] == 0)].groupby('localhost').size().to_dict()
    recv_per_node = df[df['direction'] == "RECEIVED"].groupby('localhost').size().to_dict()

    metrics = {
        "total_nodes": n_nodes,
        "total_messages": total_messages,
        "undelivered_messages": undelivered,
        "duplicate_receptions": duplicate_receptions,
        "delivery_ratios": delivery_ratios,
        "propagation_times": propagation_times,
        "hop_counts": hop_counts,
        "hop_counts_per_message": hop_counts_per_message,
        "fanouts": fanouts,
        "sent_per_node": sent_per_node,
        "recv_per_node": recv_per_node,
        "messages_missing_sent": messages_missing_sent,
    }

    return metrics, propagation_curves


def plot_metrics(metrics, propagation_curves, output_dir):
    os.makedirs(output_dir, exist_ok=True)

    # Delivery ratio distribution (histogram)
    values = [r * 100 for r in metrics["delivery_ratios"]]
    plt.figure(figsize=(6, 4))
    sns.histplot(values, bins=20, color="skyblue", edgecolor="black", stat="count")
    plt.title("Delivery Ratio Distribution", fontsize=14)
    plt.xlabel("Delivery Ratio (%)", fontsize=12)
    plt.ylabel("# Messages", fontsize=12)
    plt.xticks([0, 20, 40, 60, 80, 100])
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "delivery_ratio_distribution.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "delivery_ratio_distribution.png"), dpi=300, bbox_inches="tight")
    plt.close()

    # Delivery ratio cumulative distribution (CDF)
    sorted_vals = np.sort(values)
    cdf = np.arange(1, len(sorted_vals) + 1) / len(sorted_vals) * 100
    plt.figure(figsize=(6, 4))
    plt.plot(sorted_vals, cdf, color="darkblue", linewidth=2)
    plt.title("Delivery Ratio CDF", fontsize=14)
    plt.xlabel("Delivery Ratio (%)", fontsize=12)
    plt.ylabel("Messages (%)", fontsize=12)
    plt.xticks([0, 20, 40, 60, 80, 100])
    plt.yticks([0, 20, 40, 60, 80, 100])
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "delivery_ratio_cdf.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "delivery_ratio_cdf.png"), dpi=300, bbox_inches="tight")
    plt.close()

    # Propagation delay distribution (histogram)
    plt.figure(figsize=(6, 4))
    plt.hist(metrics["propagation_times"], bins=20, color="salmon", edgecolor="black")
    plt.title("Propagation Delay Distribution", fontsize=14)
    plt.xlabel("Delay (ms)", fontsize=12)
    plt.ylabel("# Messages", fontsize=12)
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.gca().xaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "propagation_delay_distribution.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "propagation_delay_distribution.png"), dpi=300, bbox_inches="tight")
    plt.close()

    # Propagation delay distribution (CDF)
    sorted_delays = np.sort(metrics["propagation_times"])
    cdf = np.arange(1, len(sorted_delays) + 1) / len(sorted_delays) * 100  # convert to %
    plt.figure(figsize=(6, 4))
    plt.plot(sorted_delays, cdf, color="darkred", linewidth=2)
    plt.title("Propagation Delay CDF", fontsize=14)
    plt.xlabel("Delay (ms)", fontsize=12)
    plt.ylabel("Messages (%)", fontsize=12)
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.gca().xaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "propagation_delay_cdf.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "propagation_delay_cdf.png"), dpi=300, bbox_inches="tight")
    plt.close()

    # Fanout (histogram)
    fanout_values = metrics["fanouts"]
    plt.figure(figsize=(6, 4))
    plt.hist(fanout_values, bins=20, color="lightgreen", edgecolor="black")
    plt.title("Fanout Distribution", fontsize=14)
    plt.xlabel("Fanout (# receivers per message)", fontsize=12)
    plt.ylabel("# Messages", fontsize=12)
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "fanout_distribution.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "fanout_distribution.png"), dpi=300, bbox_inches="tight")
    plt.close()

    # Fanout (CDF)
    sorted_vals = np.sort(fanout_values)
    cdf = np.arange(1, len(sorted_vals) + 1) / len(sorted_vals) * 100
    plt.figure(figsize=(6, 4))
    plt.plot(sorted_vals, cdf, color="darkgreen", linewidth=2)
    plt.title("Fanout CDF", fontsize=14)
    plt.xlabel("Fanout (# receivers per message)", fontsize=12)
    plt.ylabel("Messages (%)", fontsize=12)
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "fanout_cdf.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "fanout_cdf.png"), dpi=300, bbox_inches="tight")
    plt.close()

    # Hop count per reception
    plt.figure(figsize=(6, 4))
    unique, counts = np.unique(metrics["hop_counts"], return_counts=True)
    plt.bar(unique, counts, color="orange", edgecolor="black")
    plt.title("Hop Count Distribution (per reception)", fontsize=14)
    plt.xlabel("Hop Count", fontsize=12)
    plt.ylabel("# Receptions", fontsize=12)
    plt.xticks(unique)
    plt.gca().yaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "hop_count_distribution_receptions.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "hop_count_distribution_receptions.png"), dpi=300, bbox_inches="tight")
    plt.close()

    # Hop count per message
    plt.figure(figsize=(6, 4))
    unique, counts = np.unique(metrics["hop_counts_per_message"], return_counts=True)
    plt.bar(unique, counts, color="purple", edgecolor="black")
    plt.title("Hop Count Distribution (per message)", fontsize=14)
    plt.xlabel("Max Hop Count", fontsize=12)
    plt.ylabel("# Messages", fontsize=12)
    plt.xticks(unique)
    plt.gca().yaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "hop_count_distribution_messages.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "hop_count_distribution_messages.png"), dpi=300, bbox_inches="tight")
    plt.close()

    # Cumulative propagation curve
    if propagation_curves:
        plt.figure(figsize=(6, 4))
        max_time = max(t for curve in propagation_curves for t, _ in curve)
        time_points = np.linspace(0, max_time, 100)
        avg_curve = []

        for tp in time_points:
            values = []
            for curve in propagation_curves:
                p = 0
                for t, frac in curve:
                    if t <= tp:
                        p = frac
                    else:
                        break
                values.append(p)
            avg_curve.append(np.mean(values) * 100)

        plt.plot(time_points, avg_curve, color="blue", linewidth=2)
        plt.title("Cumulative Propagation Curve", fontsize=14)
        plt.xlabel("Time since sent (ms)", fontsize=12)
        plt.ylabel("Nodes reached (%)", fontsize=12)
        plt.gca().xaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
        plt.ylim(0, 100)
        plt.grid(True, linestyle='--', alpha=0.6)
        plt.tight_layout()
        plt.savefig(os.path.join(output_dir, "cumulative_propagation_curve.pdf"), dpi=300, bbox_inches="tight")
        plt.savefig(os.path.join(output_dir, "cumulative_propagation_curve.png"), dpi=300, bbox_inches="tight")
        plt.close()

    # Messages sent and received per node
    plt.figure(figsize=(20, 6))
    nodes = sorted(set(list(metrics["sent_per_node"].keys()) + list(metrics["recv_per_node"].keys())))
    sent = [metrics["sent_per_node"].get(n, 0) for n in nodes]
    recv = [metrics["recv_per_node"].get(n, 0) for n in nodes]
    x = np.arange(len(nodes))
    width = 0.35
    plt.bar(x - width / 2, sent, width, label="Sent", color="skyblue")
    plt.bar(x + width / 2, recv, width, label="Received", color="salmon")
    plt.title("Messages Sent and Received per Node", fontsize=14)
    plt.xlabel("Node", fontsize=12)
    plt.ylabel("# Messages", fontsize=12)
    plt.xticks(x[::10], [nodes[i] for i in range(0, len(nodes), 10)], rotation=45, ha='right')
    plt.legend()
    plt.grid(True, linestyle="--", alpha=0.5)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "messages_sent_received_per_node.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "messages_sent_received_per_node.png"), dpi=300, bbox_inches="tight")
    plt.close()


def format_report(metrics):
    def safe_stats(values):
        if not values:
            return {"min": 0, "avg": 0, "max": 0, "stdev": 0}
        return {
            "min": min(values),
            "avg": mean(values),
            "max": max(values),
            "stdev": stdev(values) if len(values) > 1 else 0,
        }

    delivery_stats = safe_stats(metrics["delivery_ratios"])
    propagation_stats = safe_stats(metrics["propagation_times"])
    hop_stats = safe_stats(metrics["hop_counts"])
    fanout_stats = safe_stats(metrics["fanouts"])

    report_lines = []
    report_lines.append("=" * 60)
    report_lines.append("MESSAGE METRICS REPORT")
    report_lines.append("=" * 60)
    report_lines.append(f"Total nodes:              {metrics['total_nodes']}")
    report_lines.append(f"Total messages:           {metrics['total_messages']}")
    report_lines.append(f"Undelivered messages:     {metrics['undelivered_messages']}")
    report_lines.append(f"Duplicate receptions:     {metrics['duplicate_receptions']}")
    report_lines.append("")

    report_lines.append("=" * 60)
    report_lines.append("Delivery Ratio (%):")
    report_lines.append("=" * 60)
    report_lines.append(f"  Min:   {delivery_stats['min'] * 100:.2f} %")
    report_lines.append(f"  Avg:   {delivery_stats['avg'] * 100:.2f} %")
    report_lines.append(f"  Max:   {delivery_stats['max'] * 100:.2f} %")
    report_lines.append(f"  Stdev: {delivery_stats['stdev'] * 100:.2f} %")
    report_lines.append("")

    report_lines.append("=" * 60)
    report_lines.append("Propagation Time (ms):")
    report_lines.append("=" * 60)
    report_lines.append(f"  Min:   {propagation_stats['min']} ms")
    report_lines.append(f"  Avg:   {propagation_stats['avg']:.2f} ms")
    report_lines.append(f"  Max:   {propagation_stats['max']} ms")
    report_lines.append(f"  Stdev: {propagation_stats['stdev']:.2f} ms")
    report_lines.append("")

    report_lines.append("=" * 60)
    report_lines.append("Hop Count:")
    report_lines.append("=" * 60)
    report_lines.append(f"  Min:   {hop_stats['min']}")
    report_lines.append(f"  Avg:   {hop_stats['avg']:.2f}")
    report_lines.append(f"  Max:   {hop_stats['max']}")
    report_lines.append("")

    report_lines.append("=" * 60)
    report_lines.append("Fanout (receivers per message):")
    report_lines.append("=" * 60)
    report_lines.append(f"  Min:   {fanout_stats['min']}")
    report_lines.append(f"  Avg:   {fanout_stats['avg']:.2f}")
    report_lines.append(f"  Max:   {fanout_stats['max']}")
    report_lines.append("")

    report_lines.append("=" * 60)
    report_lines.append("Messages Sent/Received per Node:")
    report_lines.append("=" * 60)
    all_nodes = set(metrics["sent_per_node"].keys()) | set(metrics["recv_per_node"].keys())
    for node in sorted(all_nodes):
        sent = metrics["sent_per_node"].get(node, 0)
        received = metrics["recv_per_node"].get(node, 0)
        report_lines.append(f"  {node}: sent = {sent}, received = {received}")

    return "\n".join(report_lines)


def save_report(report, filepath):
    with open(filepath, "w") as f:
        f.write(report)


def save_cache(obj, filepath):
    with open(filepath, "wb") as f:
        pickle.dump(obj, f, protocol=pickle.HIGHEST_PROTOCOL)


def load_cache(filepath):
    with open(filepath, "rb") as f:
        return pickle.load(f)


def plot_comparative(metrics_dict, curves_dict, output_dir):
    os.makedirs(output_dir, exist_ok=True)

    # Delivery Ratio CDF
    plt.figure(figsize=(6, 4))
    for exp, metrics in metrics_dict.items():
        values = [r * 100 for r in metrics["delivery_ratios"]]
        if not values:
            continue
        sorted_vals = np.sort(values)
        cdf = np.arange(1, len(sorted_vals) + 1) / len(sorted_vals) * 100
        plt.plot(sorted_vals, cdf, label=exp)
    plt.title("Cumulative Delivery Ratio (Comparison)", fontsize=14)
    plt.xlabel("Delivery Ratio (%)", fontsize=12)
    plt.ylabel("Messages (%)", fontsize=12)
    plt.legend()
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "delivery_ratio_cdf_comparison.pdf"), dpi=300)
    plt.savefig(os.path.join(output_dir, "delivery_ratio_cdf_comparison.png"), dpi=300)
    plt.close()

    # Propagation Delay CDF
    plt.figure(figsize=(6, 4))
    for exp, metrics in metrics_dict.items():
        sorted_delays = np.sort(metrics["propagation_times"])
        if not len(sorted_delays):
            continue
        cdf = np.arange(1, len(sorted_delays) + 1) / len(sorted_delays) * 100
        plt.plot(sorted_delays, cdf, label=exp)
    plt.title("Cumulative Propagation Delay (Comparison)", fontsize=14)
    plt.xlabel("Delay (ms)", fontsize=12)
    plt.ylabel("Messages (%)", fontsize=12)
    plt.gca().xaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.legend()
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "propagation_delay_cdf_comparison.pdf"), dpi=300)
    plt.savefig(os.path.join(output_dir, "propagation_delay_cdf_comparison.png"), dpi=300)
    plt.close()

    # Cumulative Propagation Curves
    plt.figure(figsize=(6, 4))
    for exp, curves in curves_dict.items():
        if not curves:
            continue
        max_time = max(t for curve in curves for t, _ in curve)
        time_points = np.linspace(0, max_time, 100)
        avg_curve = []
        for tp in time_points:
            values = []
            for curve in curves:
                p = 0
                for t, frac in curve:
                    if t <= tp:
                        p = frac
                    else:
                        break
                values.append(p)
            avg_curve.append(np.mean(values) * 100)
        plt.plot(time_points, avg_curve, label=exp)
    plt.title("Cumulative Node Coverage (Comparison)", fontsize=14)
    plt.xlabel("Time Elapsed (ms)", fontsize=12)
    plt.ylabel("Nodes Reached (%)", fontsize=12)
    plt.gca().xaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.ylim(0, 100)
    plt.legend()
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "cumulative_propagation_curve_comparison.pdf"), dpi=300)
    plt.savefig(os.path.join(output_dir, "cumulative_propagation_curve_comparison.png"), dpi=300)
    plt.close()

    # Average Hop Count per Experiment
    plt.figure(figsize=(6, 4))
    exps = []
    avgs = []
    order = []
    for exp, metrics in metrics_dict.items():
        if metrics["hop_counts_per_message"]:
            try:
                n = int(exp.split("-")[-1])
            except ValueError:
                n = float("inf")
            exps.append(exp)
            avgs.append(mean(metrics["hop_counts_per_message"]))
            order.append(n)

    sorted_items = sorted(zip(order, exps, avgs), key=lambda x: x[0])
    _, exps_sorted, avgs_sorted = zip(*sorted_items)
    colors = [plt.cm.tab10(i % 10) for i in range(len(exps_sorted))]
    plt.bar(exps_sorted, avgs_sorted, color=colors, edgecolor="black", width=0.6)
    plt.title("Average Hop Count (Comparison)", fontsize=14)
    plt.xlabel("Experiment", fontsize=12)
    plt.ylabel("Hop Count", fontsize=12)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "average_hop_count_comparison.pdf"), dpi=300)
    plt.savefig(os.path.join(output_dir, "average_hop_count_comparison.png"), dpi=300)
    plt.close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Analyze message metrics from CSV files.")
    parser.add_argument(
        "-d", "--directory",
        type=str,
        default=".",
        help="Directory containing message_metrics_*.csv files (single mode) or experiment subfolders (multi mode)"
    )
    parser.add_argument(
        "-m", "--mode",
        type=str,
        choices=["single", "multi"],
        default="single",
        help="Analysis mode: 'single' (default) or 'multi' for multiple experiments"
    )
    parser.add_argument(
        "--save-cache", action="store_true",
        help="Save computed metrics to a cache file for faster reloads")
    parser.add_argument(
        "--load-cache", action="store_true",
        help="Load metrics from cache file instead of recomputing")
    args = parser.parse_args()

    metrics_dir = args.directory
    if not os.path.isdir(metrics_dir):
        print(f"Error: Directory '{metrics_dir}' does not exist.")
        exit(1)

    if args.mode == "single":
        cache_file = os.path.join(metrics_dir, "message_metrics_cache.pkl")

        if args.load_cache and os.path.exists(cache_file):
            print(f"Loading cached metrics from {cache_file}")
            metrics, curves = load_cache(cache_file)
        else:
            metrics, curves = analyze_message_metrics(metrics_dir)
            if args.save_cache:
                save_cache((metrics, curves), cache_file)
                print(f"Cached metrics saved to {cache_file}")

        plots_dir = os.path.join(metrics_dir, "message_plots")
        plot_metrics(metrics, curves, output_dir=plots_dir)
        report = format_report(metrics)
        report_path = os.path.join(metrics_dir, "message_metrics_report.txt")
        save_report(report, filepath=report_path)
        print(report)

    elif args.mode == "multi":
        cache_file = os.path.join(metrics_dir, "message_metrics_multi_cache.pkl")

        if args.load_cache and os.path.exists(cache_file):
            print(f"Loading cached multi-metrics from {cache_file}")
            metrics_dict, curves_dict = load_cache(cache_file)
        else:
            metrics_dict = {}
            curves_dict = {}
            for sub in sorted(os.listdir(metrics_dir)):
                subdir = os.path.join(metrics_dir, sub)
                if os.path.isdir(subdir):
                    try:
                        metrics, curves = analyze_message_metrics(subdir)
                    except FileNotFoundError:
                        continue
                    metrics_dict[sub] = metrics
                    curves_dict[sub] = curves
            if args.save_cache:
                save_cache((metrics_dict, curves_dict), cache_file)
                print(f"Cached multi-metrics saved to {cache_file}")

        comp_dir = os.path.join(metrics_dir, "message_comparative_plots")
        plot_comparative(metrics_dict, curves_dict, comp_dir)
        print(f"Message comparative plots saved in {comp_dir}")
