import argparse
import json


def generate_hosts(num_hosts=170, start_port=12345):
    return [f"node{i}:{start_port + i - 1}" for i in range(1, num_hosts + 1)]


def main():
    parser = argparse.ArgumentParser(description="Generate a list of hosts with incremental ports.")
    parser.add_argument("--num_hosts", type=int, default=170, help="Number of hosts to generate (default: 170)")
    parser.add_argument("--start_port", type=int, default=12345, help="Starting port number (default: 12345)")
    parser.add_argument("--output", type=str, default="hosts.json", help="Output file path (default: hosts.json)")
    args = parser.parse_args()

    hosts = generate_hosts(args.num_hosts, args.start_port)
    data = {"hosts": hosts}

    with open(args.output, "w") as f:
        json.dump(data, f, indent=2)

    print(f"Hosts list saved to {args.output}")


if __name__ == "__main__":
    main()
