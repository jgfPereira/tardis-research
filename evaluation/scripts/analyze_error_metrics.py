import argparse
import glob
import os
import pickle

import matplotlib.pyplot as plt
import matplotlib.ticker as mticker
import numpy as np
import pandas as pd
import seaborn as sns
from scipy.stats import zscore


def analyze_error_metrics(directory):
    files = glob.glob(os.path.join(directory, "error_metrics_*.csv"))
    if not files:
        raise ValueError("No error_metrics_*.csv files found in directory.")

    dfs = []
    for f in files:
        df = pd.read_csv(f)
        dfs.append(df)
    data = pd.concat(dfs, ignore_index=True)

    metrics = {}

    errors = data["error"]
    metrics["global_error"] = {
        "count": len(errors),
        "min": errors.min(),
        "max": errors.max(),
        "mean": errors.mean(),
        "median": errors.median(),
        "stdev": errors.std(),
    }

    per_sender = {}
    for sender, group in data.groupby("origin"):
        e = group["error"]
        per_sender[sender] = {
            "count": len(e),
            "min": e.min(),
            "max": e.max(),
            "mean": e.mean(),
            "median": e.median(),
            "stdev": e.std(),
        }
    metrics["per_sender"] = per_sender

    per_receiver = {}
    for receiver, group in data.groupby("localhost"):
        e = group["error"]
        per_receiver[receiver] = {
            "count": len(e),
            "min": e.min(),
            "max": e.max(),
            "mean": e.mean(),
            "median": e.median(),
            "stdev": e.std(),
        }
    metrics["per_receiver"] = per_receiver

    data["time"] = pd.to_datetime(data["timestamp"], unit="ms")
    error_over_time = data.groupby("time")["error"].mean()
    metrics["error_over_time"] = error_over_time

    corr = data["error"].corr(data["propagationDelay"])
    metrics["error_delay_correlation"] = corr

    data["zscore"] = zscore(data["error"])
    outliers = data[np.abs(data["zscore"]) > 3]
    metrics["outliers"] = outliers

    sorted_errors = np.sort(errors)
    cdf = np.arange(1, len(sorted_errors) + 1) / len(sorted_errors)
    metrics["error_cdf"] = (sorted_errors, cdf)
    return data, metrics


def plot_metrics(data, metrics, output_dir):
    os.makedirs(output_dir, exist_ok=True)

    # Error distribution histogram
    plt.figure(figsize=(7, 5))
    sns.histplot(data["error"], bins=50, kde=True, color="skyblue", edgecolor="black", alpha=0.7)
    sns.kdeplot(data["error"], color="blue", lw=2)
    plt.xlabel("Error (km)", fontsize=13, labelpad=10)
    plt.ylabel("Count", fontsize=13, labelpad=10)
    plt.title("Error Distribution", fontsize=15, pad=15)
    plt.yscale("log")
    plt.gca().yaxis.set_major_formatter(
        mticker.FuncFormatter(lambda y, _: f"{int(y):,}" if y == int(y) and y > 0 else ""))
    plt.gca().xaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.xticks(rotation=30)
    plt.grid(True, linestyle="--", alpha=0.6)
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "error_distribution.png"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "error_distribution.pdf"), dpi=300, bbox_inches="tight")
    plt.close()

    # Error evolution over time
    plt.figure(figsize=(10, 5))
    error_df = metrics["error_over_time"]
    times = (error_df.index - error_df.index[0]).total_seconds()
    mean_error = error_df.rolling(window=5, min_periods=1).mean()
    plt.plot(times, mean_error.values, color="blue", linewidth=2, marker="o", label="Mean Error")
    plt.xlabel("Time (s)", fontsize=12)
    plt.ylabel("Error (km)", fontsize=12)
    plt.gca().yaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.title("Error Evolution Over Time", fontsize=14)
    plt.grid(True, which="both", linestyle="--", alpha=0.6)
    plt.legend()
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "error_over_time.png"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "error_over_time.pdf"), dpi=300, bbox_inches="tight")
    plt.close()

    # Cumulative Distribution of Error
    plt.figure(figsize=(8, 5))
    sorted_errors, cdf = metrics["error_cdf"]
    plt.plot(sorted_errors, cdf * 100, color="blue", linewidth=2, marker='o',
             markevery=max(len(sorted_errors) // 50, 1))
    plt.xlabel("Error (km)", fontsize=12)
    plt.ylabel("Fraction of Messages (%)", fontsize=12)
    plt.title("Cumulative Distribution of Error", fontsize=14)
    plt.xscale('log')
    plt.grid(True, linestyle="--", alpha=0.5)
    for perc in [50, 90, 95]:
        plt.axhline(y=perc, color='gray', linestyle='--', alpha=0.5)
        plt.text(sorted_errors[-1] * 0.9, perc + 1, f"{perc}%", color='gray', fontsize=10)
    plt.gca().yaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.gca().xaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "error_cdf.png"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "error_cdf.pdf"), dpi=300, bbox_inches="tight")
    plt.close()

    # Error vs propagation delay scatter
    plt.figure(figsize=(10, 6))
    plt.scatter(data["propagationDelay"], data["error"], alpha=0.5, color="purple", s=20)
    plt.xlabel("Propagation Delay (ms)", fontsize=12)
    plt.ylabel("Error (km)", fontsize=12)
    plt.title(f"Error vs. Propagation Delay (Pearson r = {metrics['error_delay_correlation']:.2f})", fontsize=14)
    plt.grid(True, linestyle="--", alpha=0.3)
    plt.gca().xaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.gca().yaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "error_vs_delay.png"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "error_vs_delay.pdf"), dpi=300, bbox_inches="tight")
    plt.close()

    # Error vs propagation delay hexbin
    plt.figure(figsize=(10, 6))
    hb = plt.hexbin(data["propagationDelay"], data["error"], gridsize=50, cmap="Purples", mincnt=1, linewidths=0.5)
    cb = plt.colorbar(hb)
    cb.set_label("Number of Points", fontsize=12)
    plt.xlabel("Propagation Delay (ms)", fontsize=12)
    plt.ylabel("Error (km)", fontsize=12)
    plt.title("Error vs. Propagation Delay", fontsize=14)
    plt.yscale('log')
    plt.grid(True, linestyle="--", alpha=0.3)
    plt.gca().xaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.gca().yaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "error_vs_delay_hexbin.png"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "error_vs_delay_hexbin.pdf"), dpi=300, bbox_inches="tight")
    plt.close()

    # Error per sender (violin + swarm)
    plt.figure(figsize=(12, 6))
    sender_counts = data.groupby("origin").size()
    top_senders = sender_counts.nlargest(20).index
    subset_data = data[data["origin"].isin(top_senders)]
    median_order = subset_data.groupby("origin")["error"].median().sort_values().index
    sns.violinplot(x="origin", y="error", data=subset_data, order=median_order, inner="quartile", color="skyblue")
    max_points = 3000
    sns.stripplot(x="origin", y="error", data=subset_data.sample(min(max_points, len(subset_data))), order=median_order,
                  color="purple", alpha=0.6, size=2, jitter=0.25)
    plt.xlabel("Sender", fontsize=12)
    plt.ylabel("Error (km)", fontsize=12)
    plt.title("Error Distribution per Sender (Top 20 by Message Count)", fontsize=14)
    plt.yscale('log')
    plt.gca().minorticks_off()
    plt.xticks(rotation=45, ha="right", fontsize=10)
    plt.yticks(fontsize=10)
    plt.grid(True, linestyle="--", alpha=0.5, axis="y")
    plt.gca().yaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
    plt.tight_layout()
    plt.savefig(os.path.join(output_dir, "error_per_sender.png"), dpi=300, bbox_inches="tight")
    plt.savefig(os.path.join(output_dir, "error_per_sender.pdf"), dpi=300, bbox_inches="tight")
    plt.close()


def format_report(metrics):
    lines = []
    lines.append("=" * 60)
    lines.append("ERROR METRICS REPORT")
    lines.append("=" * 60)

    g = metrics["global_error"]
    lines.append("=" * 60)
    lines.append("Global Error Statistics:")
    lines.append("=" * 60)
    lines.append(
        f"  Count={g['count']}, Min={g['min']:.2f}, Max={g['max']:.2f}, "
        f"Mean={g['mean']:.2f}, Median={g['median']:.2f}, Stdev={g['stdev']:.2f}"
    )
    lines.append("")

    lines.append("=" * 60)
    lines.append("Error vs Propagation Delay:")
    lines.append("=" * 60)
    lines.append(f"Correlation between error and propagation delay: {metrics['error_delay_correlation']:.3f}")
    lines.append("")

    lines.append("=" * 60)
    lines.append("Outliers (|z-score| > 3):")
    lines.append("=" * 60)
    lines.append(f"Outlier count: {len(metrics['outliers'])}")
    lines.append("")

    lines.append("=" * 60)
    lines.append("Per-Sender Error Statistics:")
    lines.append("=" * 60)
    for sender, s in metrics["per_sender"].items():
        lines.append(
            f"  {sender}: Count={s['count']}, Min={s['min']:.2f}, Max={s['max']:.2f}, "
            f"Mean={s['mean']:.2f}, Median={s['median']:.2f}, Stdev={s['stdev']:.2f}"
        )
    lines.append("")

    lines.append("=" * 60)
    lines.append("Per-Receiver Error Statistics:")
    lines.append("=" * 60)
    for recv, s in metrics["per_receiver"].items():
        lines.append(
            f"  {recv}: Count={s['count']}, Min={s['min']:.2f}, Max={s['max']:.2f}, "
            f"Mean={s['mean']:.2f}, Median={s['median']:.2f}, Stdev={s['stdev']:.2f}"
        )
    lines.append("")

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


def plot_comparative(curves_dict, output_dir):
    os.makedirs(output_dir, exist_ok=True)

    colors = plt.get_cmap("tab10").colors
    for i, (exp, curve) in enumerate(curves_dict.items()):
        if curve.empty:
            continue
        plt.figure(figsize=(10, 5))
        times = (curve.index - curve.index[0]).total_seconds()
        mean_error = curve.rolling(window=5, min_periods=1).mean()
        color = colors[i % len(colors)]
        plt.plot(times, mean_error.values, linewidth=2, marker="o", label=exp, color=color, rasterized=True)
        plt.xlabel("Time (s)", fontsize=12)
        plt.ylabel("Error (km)", fontsize=12)
        plt.gca().yaxis.set_major_formatter(mticker.FuncFormatter(lambda x, _: f"{int(x):,}"))
        plt.title("Error Evolution", fontsize=14)
        plt.grid(True, which="both", linestyle="--", alpha=0.6)
        plt.legend()
        plt.tight_layout()
        safe_exp = exp.replace(" ", "_").replace("/", "_")
        plt.savefig(os.path.join(output_dir, f"error_over_time_{safe_exp}.png"),
                    dpi=300, bbox_inches="tight")
        plt.savefig(os.path.join(output_dir, f"error_over_time_{safe_exp}.pdf"),
                    dpi=300, bbox_inches="tight")
        plt.close()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Analyze error metrics from CSV files.")
    parser.add_argument(
        "-d", "--directory",
        type=str,
        default=".",
        help="Directory containing error_metrics_*.csv files (single mode) or experiment subfolders (multi mode)"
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
        cache_file = os.path.join(metrics_dir, "error_metrics_cache.pkl")

        if args.load_cache and os.path.exists(cache_file):
            print(f"Loading cached error metrics from {cache_file}")
            data, metrics = load_cache(cache_file)
        else:
            data, metrics = analyze_error_metrics(metrics_dir)
            if args.save_cache:
                save_cache((data, metrics), cache_file)
                print(f"Cached error metrics saved to {cache_file}")

        plots_dir = os.path.join(metrics_dir, "error_plots")
        plot_metrics(data, metrics, plots_dir)
        report = format_report(metrics)
        report_path = os.path.join(metrics_dir, "error_metrics_report.txt")
        save_report(report, filepath=report_path)
        print(report)

    elif args.mode == "multi":
        cache_file = os.path.join(metrics_dir, "error_metrics_multi_cache.pkl")

        if args.load_cache and os.path.exists(cache_file):
            print(f"Loading cached multi error metrics from {cache_file}")
            curves_dict = load_cache(cache_file)
        else:
            curves_dict = {}
            for sub in sorted(os.listdir(metrics_dir)):
                subdir = os.path.join(metrics_dir, sub)
                if not os.path.isdir(subdir):
                    continue
                try:
                    data, metrics = analyze_error_metrics(subdir)
                except ValueError:
                    continue
                curves_dict[sub] = metrics["error_over_time"]
            if args.save_cache:
                save_cache(curves_dict, cache_file)
                print(f"Cached multi error metrics saved to {cache_file}")

        comp_dir = os.path.join(metrics_dir, "error_comparative_plots")
        plot_comparative(curves_dict, comp_dir)
        print(f"Error comparative plots saved to {comp_dir}")
