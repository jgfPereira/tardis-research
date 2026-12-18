import argparse
import csv
import glob
import os
import pickle
from collections import Counter, defaultdict

import matplotlib.pyplot as plt
import numpy as np
import seaborn as sns


def parse_state_metrics(file_path):
    data = defaultdict(dict)  # timeslot -> {node: state_hash}
    localhost = None
    with open(file_path, "r") as f:
        reader = csv.DictReader(f)
        for row in reader:
            localhost = row["localhost"]
            ts = int(row["timeslot"])
            states = {}
            if row["known_states"].strip():
                for kv in row["known_states"].split(";"):
                    node, state = kv.split("=")
                    states[node] = state
            data[ts] = states
    return localhost, data


def load_all_state_metrics(directory):
    all_data = {}
    for file in glob.glob(os.path.join(directory, "state_metrics_*.csv")):
        node, data = parse_state_metrics(file)
        all_data[node] = data
    return all_data


def stable_mode(values):
    """Choose the lexicographically smallest hash if several share the top count."""
    counts = Counter(values)
    return min(counts, key=lambda value: (-counts[value], value))


def analyze_state_metrics(all_data):
    metrics = {}

    all_nodes = set()
    for node_data in all_data.values():
        for states in node_data.values():
            all_nodes.update(states.keys())
    total_nodes = len(all_nodes)

    # --- Per-node saturation (min/avg/max across timeslots)
    per_node_saturation = {}
    for node, timeslots in all_data.items():
        values = []
        for ts, states in timeslots.items():
            values.append(len(states) / total_nodes if total_nodes else 0.0)
        per_node_saturation[node] = {
            "min": float(np.min(values)),
            "avg": float(np.mean(values)),
            "max": float(np.max(values)),
        }

    # --- State convergence (fraction of nodes with majority state at each timeslot)
    timeslot_states = defaultdict(list)
    for node, timeslots in all_data.items():
        for ts, states in timeslots.items():
            timeslot_states[ts].append(states)

    convergence = {}
    for ts, snapshots in timeslot_states.items():
        all_state_views = []
        for s in snapshots:
            hashes = [h for h in s.values()]
            if hashes:
                most_common = stable_mode(hashes)
                all_state_views.append(most_common)
        if all_state_views:
            majority = stable_mode(all_state_views)
            frac = sum(1 for v in all_state_views if v == majority) / len(all_state_views)
            convergence[ts] = frac

    # --- Full convergence timeslot
    full_convergence = None
    for ts in sorted(convergence.keys()):
        if convergence[ts] == 1.0:
            full_convergence = ts
            break

    # --- Global coverage (min/avg/max across nodes at each timeslot)
    timeslot_coverages = defaultdict(list)
    for node, timeslots in all_data.items():
        for ts, states in timeslots.items():
            coverage = len(states) / total_nodes if total_nodes else 0.0
            timeslot_coverages[ts].append(coverage)
    global_coverage = {}
    for ts, vals in timeslot_coverages.items():
        global_coverage[ts] = {
            "min": float(np.min(vals)),
            "avg": float(np.mean(vals)),
            "max": float(np.max(vals)),
        }

    # --- Pairwise agreement ratios
    nodes = list(all_data.keys())
    pairwise = defaultdict(dict)
    for i in range(len(nodes)):
        for j in range(i + 1, len(nodes)):
            ni, nj = nodes[i], nodes[j]
            times = set(all_data[ni].keys()) & set(all_data[nj].keys())
            agree_count = total_count = 0
            for ts in times:
                si, sj = all_data[ni][ts], all_data[nj][ts]
                common_nodes = set(si.keys()) & set(sj.keys())
                for target in common_nodes:
                    total_count += 1
                    if si[target] == sj[target]:
                        agree_count += 1
            ratio = agree_count / total_count if total_count else 0.0
            pairwise[ni][nj] = ratio
            pairwise[nj][ni] = ratio

    metrics["per_node_saturation"] = per_node_saturation
    metrics["convergence"] = convergence
    metrics["full_convergence"] = full_convergence
    metrics["global_coverage"] = global_coverage
    metrics["pairwise_agreement"] = pairwise

    return metrics


def plot_metrics(metrics, output_dir):
    os.makedirs(output_dir, exist_ok=True)

    # Convergence CDF
    convergence = metrics["convergence"]
    times = sorted(convergence.keys())
    vals = [convergence[t] * 100 for t in times]
    plt.figure(figsize=(7, 5))
    plt.step(times, vals, where="post", color="blue", linewidth=2, label="Convergence CDF")
    plt.scatter(times, vals, color="blue", s=20, zorder=3)
    plt.xlabel("Timeslot", fontsize=12)
    plt.ylabel("Convergence (%)", fontsize=12)
    plt.title("Cumulative State Convergence", fontsize=14)
    plt.ylim(0, 100)
    plt.yticks(range(0, 101, 20))
    plt.grid(True, which="both", linestyle="--", alpha=0.6)
    plt.legend()
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "state_convergence.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "state_convergence.png"), dpi=300, bbox_inches="tight")
    plt.close()

    # Global coverage CDF
    global_coverage = metrics["global_coverage"]
    times = sorted(global_coverage.keys())
    mins = [global_coverage[t]["min"] * 100 for t in times]
    avgs = [global_coverage[t]["avg"] * 100 for t in times]
    maxs = [global_coverage[t]["max"] * 100 for t in times]
    plt.figure(figsize=(7, 5))
    plt.fill_between(times, mins, maxs, color="lightblue", alpha=0.3, label="Min–Max range")
    plt.step(times, avgs, where="post", color="blue", linewidth=2, label="Average")
    plt.scatter(times, avgs, color="blue", s=20, zorder=3)
    plt.xlabel("Timeslot", fontsize=12)
    plt.ylabel("Coverage (%)", fontsize=12)
    plt.title("Global Coverage over Time", fontsize=14)
    plt.ylim(0, 100)
    plt.yticks(range(0, 101, 20))
    plt.grid(True, which="both", linestyle="--", alpha=0.6)
    plt.legend()
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "global_coverage.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "global_coverage.png"), dpi=300, bbox_inches="tight")
    plt.close()

    # Per-node saturation distribution
    sat = metrics["per_node_saturation"]
    data = {
        "min": [v["min"] * 100 for v in sat.values()],
        "avg": [v["avg"] * 100 for v in sat.values()],
        "max": [v["max"] * 100 for v in sat.values()],
    }
    plt.figure(figsize=(6, 5))
    sns.violinplot(data=[data["min"], data["avg"], data["max"]],
                   palette="pastel", inner="box", cut=0)
    plt.xticks([0, 1, 2], ["Min", "Avg", "Max"])
    plt.ylabel("Saturation (%)", fontsize=12)
    plt.title("Per-Node Saturation Distribution", fontsize=14)
    plt.ylim(0, 100)
    plt.yticks(range(0, 101, 20))
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "per_node_saturation.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "per_node_saturation.png"), dpi=300, bbox_inches="tight")
    plt.close()

    # Pairwise agreement heatmap (subset of nodes)
    pairwise = metrics["pairwise_agreement"]
    nodes = sorted(pairwise.keys())
    matrix = np.zeros((len(nodes), len(nodes)))
    for i, ni in enumerate(nodes):
        for j, nj in enumerate(nodes):
            if i == j:
                matrix[i, j] = 1.0
            else:
                matrix[i, j] = pairwise[ni].get(nj, 0.0)
    avg_agreement = np.array([np.mean([matrix[i, j] for j in range(len(nodes)) if i != j])
                              for i in range(len(nodes))])
    subset_size = 5
    sorted_indices = np.argsort(avg_agreement)
    step = max(len(nodes) // subset_size, 1)
    subset_indices = sorted_indices[::step][:subset_size]
    subset_nodes = [nodes[i] for i in subset_indices]
    subset_matrix = matrix[np.ix_(subset_indices, subset_indices)]
    plt.figure(figsize=(7, 6))
    sns.heatmap(subset_matrix * 100, xticklabels=subset_nodes, yticklabels=subset_nodes, annot=True, fmt=".1f",
                cmap="YlGnBu", vmin=0, vmax=100, cbar_kws={"label": "Agreement (%)"}, linewidths=0.5,
                linecolor=(0.5, 0.5, 0.5, 0.3), annot_kws={"size": 9})
    plt.xticks(rotation=45, ha="right")
    plt.title(f"Pairwise Agreement Heatmap (Subset of {subset_size} Nodes)")
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "pairwise_agreement_heatmap_subset.png"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "pairwise_agreement_heatmap_subset.pdf"), dpi=300, bbox_inches="tight")
    plt.close()


def format_report(metrics):
    lines = []
    lines.append("=" * 60)
    lines.append("STATE METRICS REPORT")
    lines.append("=" * 60)

    lines.append("=" * 60)
    lines.append("SUMMARY")
    lines.append("=" * 60)
    sat_min = min(v["min"] for v in metrics["per_node_saturation"].values()) * 100
    sat_avg = np.mean([v["avg"] for v in metrics["per_node_saturation"].values()]) * 100
    sat_max = max(v["max"] for v in metrics["per_node_saturation"].values()) * 100
    lines.append(f"Per-node saturation (across timeslots): min={sat_min:.1f}%, avg={sat_avg:.1f}%, max={sat_max:.1f}%")

    series = metrics["convergence"]
    peak_conv = max(series.values(), default=0) * 100
    final_conv = series[max(series)] * 100 if series else 0
    lines.append(f"Peak convergence: {peak_conv:.1f}%")
    lines.append(f"Final convergence: {final_conv:.1f}%")
    if metrics["full_convergence"] is not None:
        lines.append(f"Full convergence achieved at timeslot {metrics['full_convergence']}")
    else:
        lines.append("Full convergence not achieved")

    coverage_values = [stats["avg"] for stats in metrics["global_coverage"].values()]
    coverage_avg = np.mean(coverage_values) * 100 if coverage_values else 0
    lines.append(f"Average global coverage across timeslots: {coverage_avg:.1f}%")

    pairwise_ratios = []
    for ni, others in metrics["pairwise_agreement"].items():
        pairwise_ratios.extend(others.values())
    if pairwise_ratios:
        lines.append(f"Average pairwise agreement: {np.mean(pairwise_ratios) * 100:.1f}%")
        lines.append(f"Min pairwise agreement: {np.min(pairwise_ratios) * 100:.1f}%")
        lines.append(f"Max pairwise agreement: {np.max(pairwise_ratios) * 100:.1f}%")
    lines.append("")

    lines.append("=" * 60)
    lines.append("DETAILED METRICS")
    lines.append("=" * 60)

    lines.append("=" * 60)
    lines.append("Per-Node Saturation (min/avg/max across timeslots):")
    lines.append("=" * 60)
    for node, stats in metrics["per_node_saturation"].items():
        lines.append(
            f"  {node}: min={stats['min'] * 100:.1f}%, avg={stats['avg'] * 100:.1f}%, max={stats['max'] * 100:.1f}%")
    lines.append("")

    lines.append("=" * 60)
    lines.append("Convergence over time:")
    lines.append("=" * 60)
    for ts, frac in sorted(metrics["convergence"].items()):
        lines.append(f"  Timeslot {ts}: {frac * 100:.1f}%")
    lines.append("")

    lines.append("=" * 60)
    lines.append("Global Coverage:")
    lines.append("=" * 60)
    for ts, stats in sorted(metrics["global_coverage"].items()):
        lines.append(
            f"  Timeslot {ts}: min={stats['min'] * 100:.1f}%, avg={stats['avg'] * 100:.1f}%, max={stats['max'] * 100:.1f}%"
        )
    lines.append("")

    lines.append("=" * 60)
    lines.append("Pairwise Agreement Ratios:")
    lines.append("=" * 60)
    for ni, others in metrics["pairwise_agreement"].items():
        for nj, ratio in others.items():
            lines.append(f"  {ni} vs {nj}: {ratio * 100:.1f}%")

    return "\n".join(lines)


def save_report(report, filepath):
    with open(filepath, "w") as f:
        f.write(report)


def save_cache(obj, filepath):
    with open(filepath, "wb") as f:
        pickle.dump(obj, f, protocol=pickle.HIGHEST_PROTOCOL)


def load_cache(filepath):
    with open(filepath, "rb") as f:
        return pickle.load(f)


def plot_comparative(metrics_dict, output_dir):
    os.makedirs(output_dir, exist_ok=True)

    # Comparative Convergence CDF
    plt.figure(figsize=(7, 5))
    for exp, metrics in metrics_dict.items():
        conv = metrics["convergence"]
        times = sorted(conv.keys())
        vals = [conv[t] * 100 for t in times]
        if times:
            plt.step(times, vals, where="post", linewidth=2, label=exp)
    plt.xlabel("Timeslot", fontsize=12)
    plt.ylabel("Convergence (%)", fontsize=12)
    plt.title("Cumulative State Convergence", fontsize=14)
    plt.ylim(0, 100)
    plt.yticks(range(0, 101, 20))
    plt.grid(True, which="both", linestyle="--", alpha=0.6)
    plt.legend()
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "comparative_state_convergence.pdf"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "comparative_state_convergence.png"), dpi=300, bbox_inches="tight")
    plt.close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Analyze state metrics from CSV files.")
    parser.add_argument(
        "-d", "--directory",
        type=str,
        default=".",
        help="Directory containing state_metrics_*.csv files (single mode) or experiment subfolders (multi mode)")
    parser.add_argument(
        "-m", "--mode",
        type=str, choices=["single", "multi"],
        default="single",
        help="Analysis mode: 'single' (default) or 'multi' for multiple experiments")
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
        cache_file = os.path.join(metrics_dir, "state_metrics_cache.pkl")

        if args.load_cache and os.path.exists(cache_file):
            print(f"Loading cached metrics from {cache_file}")
            metrics = load_cache(cache_file)
        else:
            all_data = load_all_state_metrics(metrics_dir)
            metrics = analyze_state_metrics(all_data)
            if args.save_cache:
                save_cache(metrics, cache_file)
                print(f"Cached metrics saved to {cache_file}")

        plots_dir = os.path.join(metrics_dir, "state_plots")
        plot_metrics(metrics, plots_dir)
        report = format_report(metrics)
        save_report(report, os.path.join(metrics_dir, "state_metrics_report.txt"))
        print(report)

    elif args.mode == "multi":
        metrics_dict = {}
        comp_dir = os.path.join(metrics_dir, "state_comparative_plots")
        cache_file = os.path.join(metrics_dir, "state_metrics_multi_cache.pkl")

        if args.load_cache and os.path.exists(cache_file):
            print(f"Loading cached multi-metrics from {cache_file}")
            metrics_dict = load_cache(cache_file)
        else:
            for sub in sorted(os.listdir(metrics_dir)):
                subdir = os.path.join(metrics_dir, sub)
                if os.path.isdir(subdir):
                    all_data = load_all_state_metrics(subdir)
                    if not all_data:
                        continue
                    metrics = analyze_state_metrics(all_data)
                    metrics_dict[sub] = metrics
            if args.save_cache:
                save_cache(metrics_dict, cache_file)
                print(f"Cached multi-metrics saved to {cache_file}")

        plot_comparative(metrics_dict, comp_dir)
        print(f"State comparative plots saved in {comp_dir}")
