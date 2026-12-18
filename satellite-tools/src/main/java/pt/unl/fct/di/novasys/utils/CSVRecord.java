package pt.unl.fct.di.novasys.utils;

public class CSVRecord {
    private final double time;
    private final double x;
    private final double y;
    private final double z;

    public CSVRecord(double time, double x, double y, double z) {
        this.time = time;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public double getTime() {
        return time;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getZ() {
        return z;
    }

    @Override
    public String toString() {
        return "CSVRecord{" +
               "time=" + time +
               ", x=" + x +
               ", y=" + y +
               ", z=" + z +
               '}';
    }
}