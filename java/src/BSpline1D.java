import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class BSpline1D {

    private final Matrix points;
    private final double[] knots;
    private final int p;

    public BSpline1D(final Matrix points, final double[] knots, int p) throws AssertionError {
        assert points.width() == 2;

        // check for correct knot vector length
        assert knots.length == points.height() + p + 1 : "knots.length == points.length + p + 1";
        // check if knot vector is ascending
        double before = knots[0];
        for (double k : knots) {
            assert !(k < before) : "Knots must be in non descending order";
            before = k;
        }

        this.points = points;
        this.knots = knots;
        this.p = p;
    }

    // cox de boor
    // https://en.wikipedia.org/wiki/B-spline
    private double basis_recursive(int p, int i, double t) {
        if (p == 0)
            return knots[i] <= t && t < knots[i + 1] ? 1. : 0.;

        double left, right;
        left = right = 0.0;

        double d1 = knots[i + p] - knots[i];
        double d2 = knots[i + p + 1] - knots[i + 1];

        if (d1 > 0) {
            double u1 = t - knots[i];
            left = (u1 / d1) * basis_recursive(p - 1, i, t);
        }
        if (d2 > 0) {
            double u2 = knots[i + p + 1] - t;
            right = (u2 / d2) * basis_recursive(p - 1, i + 1, t);
        }

        return left + right;
    }

    private double[] basis_seq(double t) {
        int m = knots.length;

        double[] b = new double[m - 1];
        for (int i = 0; i < m - 1; i++)
            b[i] = knots[i] <= t && t < knots[i + 1] ? 1. : 0.;

        for (int d = 1; d <= p; d++) {
            for (int i = 0; i < m - 1 - d; i++) {
                double left = 0.0;
                double right = 0.0;

                double d1 = knots[i + d] - knots[i];
                double d2 = knots[i + d + 1] - knots[i + 1];

                if (d1 > 0)
                    left = (t - knots[i]) / d1 * b[i];
                if (d2 > 0)
                    right = (knots[i + d + 1] - t) / d2 * b[i + 1];

                b[i] = left + right;
            }
        }

        double[] res = new double[points.height()];
        System.arraycopy(b, 0, res, 0, res.length);
        return res;
    }

    public Matrix solve_matmul(int samples) {
        int n = points.height();

        Matrix W = new Matrix(n, samples + 1);

        for (int y = 0; y <= samples; y++) {
            double t = (double) y / samples;
            double[] row = basis_seq(t);
            for (int x = 0; x < n; x++)
                W.set(x, y, row[x]);
        }

        Matrix res = Matrix.matmul(W, points);
        res.set(0, samples, points.get(0, n - 1));
        res.set(1, samples, points.get(1, n - 1));

        return res;
    }

    public Point[] solve(int samples) {
        final int n = points.height();

        double t0 = knots[p];
        double t1 = knots[n];

        Point[] results = new Point[samples + 1];
        final int x = 0;
        final int y = 1;
        for (int s = 0; s <= samples; s++) {
            // turn samples
            double t = t0 + (t1 - t0) * ((double) s / samples);

            Point point = new Point(0., 0.);

            if (t < t1) {
                double[] w = basis_seq(t);
                for (int i = 0; i < n; i++) {
                    // double w = basis(p, i, t);
                    point.x += w[i] * points.get(x, i);
                    point.y += w[i] * points.get(y, i);
                }
            } else {
                point.x = points.get(x, n - 1);
                point.y = points.get(y, n - 1);
            }

            results[s] = point;
        }

        return results;
    }

    // counts the occurance of a value in an array
    private static int multiplicity(double[] array, double val) {
        int count = 0;
        for (double a : array)
            count += Math.abs(val - a) < 1e-12 ? 1 : 0;
        return count;
    }

    private static double[] array_insert(double[] array, int index, double value) {
        var newArray = new double[array.length + 1];
        System.arraycopy(array, 0, newArray, 0, index);
        newArray[index] = value;
        System.arraycopy(array, index, newArray, index + 1, array.length - index);
        return newArray;
    }

    // finds the interval [x_i, x_{i+1}) in which val lies.
    // returns the index of x_i
    private static int findSpan(double[] array, double val) {
        for (int i = 0; i < array.length - 1; i++)
            if (val >= array[i] && val < array[i + 1])
                return i;
        return array.length;
    }

    public List<Matrix> extract() {
        double[] U = knots.clone();

        final var innerKnots = Arrays.stream(U).limit(U.length - p - 1).skip(p +
                1).distinct().toArray();

        Matrix T = Matrix.identity(points.height());

        // calculate C
        for (double u : innerKnots) {
            while (multiplicity(U, u) < p) {
                int newDim = T.width();

                // int m = multiplicity(U, u);
                int k = findSpan(U, u);

                Matrix Tn = new Matrix(newDim + 1, newDim);
                for (int i = 0; i < newDim + 1; i++) {
                    if (i <= k - p)
                        Tn.set(i, i, 1);
                    else if (i <= k - 1) {
                        double a = (u - U[i]) / (U[i + p] - U[i]);
                        Tn.set(i, i, a);
                        Tn.set(i, i - 1, 1 - a);
                    } else
                        Tn.set(i, i - 1, 1);
                }

                T = Matrix.matmul(T, Tn);
                U = array_insert(U, k, u);
            }
        }

        // extract
        List<Integer> nonZeroSpans = new ArrayList<>();
        for (int i = 0; i < knots.length - 1; i++)
            if (knots[i] < knots[i + 1])
                nonZeroSpans.add(i);

        List<Matrix> elements = new ArrayList<>(nonZeroSpans.size());
        int e = 0;
        for (int k : nonZeroSpans) {
            Matrix m = T.range(p * e, k - p, p * e + p + 1, k + 1);
            elements.add(m);
            e++;
        }

        return elements;
    }

    static double binom(int n, int k) {
        double acc = 1;
        for (int i = 0; i < k; i++)
            acc *= (double) (n - i) / (double) (i + 1);
        return acc;
    }

    public Matrix bernstein(double xi) {
        var m = new Matrix(1, p + 1);
        for (int i = 0; i <= p; i++) {
            double b = binom(p, i) * Math.pow(xi, i) * Math.pow(1 - xi, p - i);
            m.set(0, i, b);
        }
        return m;
    }

    static void main() {
        System.out.println("Command: java src/BSpline1D.java > results.txt");

        final double[] knots = { 0, 0, 0, 1, 2, 3, 3, 3 };
        final var points = new Matrix(new double[][] {
                { 0, 0 },
                { 1, 2 },
                { 2, 3 },
                { 3, 7 },
                { 4, 4 },
        });
        int p = 2;

        try {
            final BSpline1D spline = new BSpline1D(points, knots, p);

            int sampleSize = 10;
            var before = System.nanoTime();
            final var samples = spline.solve(sampleSize);
            var after = System.nanoTime();

            for (var point : samples)
                System.out.println(point);
            System.out.printf("Solve took %d µs\n", (after - before) / 1000);

            var beforeC = System.nanoTime();
            var C = spline.extract();
            var afterC = System.nanoTime();

            var b = spline.bernstein(0.5);
            System.out.println("B = ");
            System.out.println(b);

            for (int i = 0; i < C.size(); i++) {
                var ce = C.get(i);
                System.out.printf("C^%d = %n", i + 1);
                System.out.println(ce);

                var n = Matrix.matmul(ce, b);
                System.out.printf("N^%d = %n", i + 1);
                System.out.println(n);
            }

            System.out.printf("Extraction took %d µs\n", (afterC - beforeC) / 1000);
        } catch (AssertionError e) {
            System.out.println(e);
        }

    }
}
