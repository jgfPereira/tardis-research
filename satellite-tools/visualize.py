import pandas as pd
import plotly.graph_objects as go

df = pd.read_csv("orbit_data.csv")

fig = go.Figure()

fig.add_trace(go.Scatter3d(
    x=df["X"], y=df["Y"], z=df["Z"],
    mode="lines",
    name="Orbit Path",
    line=dict(color='blue', width=4)
))

fig.add_trace(go.Scatter3d(
    x=[0], y=[0], z=[0],
    mode="markers",
    marker=dict(size=10, color="blue"),
    name="Earth"
))

fig.update_layout(
    title="Keplerian Orbit Visualization",
    scene=dict(
        xaxis_title="X Position (m)",
        yaxis_title="Y Position (m)",
        zaxis_title="Z Position (m)"
    ),
    margin=dict(r=10, l=10, b=10, t=40),
    showlegend=True
)

fig.show()