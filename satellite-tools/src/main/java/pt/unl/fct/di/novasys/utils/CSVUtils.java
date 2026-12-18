package pt.unl.fct.di.novasys.utils;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class CSVUtils {
    private static final String HEADER = "Time,X,Y,Z";
    private static final String DELIMITER = ",";

    private CSVUtils() {
    }

    public static List<CSVRecord> readOrbitData(String path) {
        final List<CSVRecord> records = new ArrayList<>();
        try (final BufferedReader br = new BufferedReader(new FileReader(path))) {
            final String header = br.readLine();
            if (!checkHeader(header)) {
                System.err.println("Invalid orbit data file format. CSV header must be '" + HEADER + "'.");
                System.exit(1);
            }
            String line;
            while ((line = br.readLine()) != null) {
                final String[] data = line.split(DELIMITER);
                if (data.length != 4) {
                    System.err.println("Invalid orbit data file format. Each line must have 4 values.");
                    System.exit(1);
                }
                final double time = Double.parseDouble(data[0]);
                final double x = Double.parseDouble(data[1]);
                final double y = Double.parseDouble(data[2]);
                final double z = Double.parseDouble(data[3]);
                records.add(new CSVRecord(time, x, y, z));
            }
        } catch (IOException e) {
            System.err.println("Error reading orbit data file.");
            e.printStackTrace();
            System.exit(1);
        }
        return records;
    }

    private static boolean checkHeader(String header) {
        return header != null && header.trim().equalsIgnoreCase(HEADER);
    }

}