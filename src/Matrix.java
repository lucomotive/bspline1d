import java.util.function.BiFunction;
import java.util.function.Function;

public class Matrix {
    public static class DimensionsDoNotMatch extends RuntimeException {
        public DimensionsDoNotMatch(String message) {
            super(message);
        }
    }

    private final double[] data;
    private final int width;
    private final int height;

    public Matrix(int width, int height) {
        this.data = new double[width * height];
        this.width = width;
        this.height = height;
    }

    public Matrix(double[][] array) throws DimensionsDoNotMatch {
        if (array.length == 0)
            throw new DimensionsDoNotMatch("Can not create zero sized matrix");

        // check
        int height = array.length;
        int width = array[0].length;
        for (int i = 0; i < array.length; i++)
            if (array[i].length != width)
                throw new DimensionsDoNotMatch("Array lengths do not match");

        double[] data = new double[width * height];
        int rows = 0;
        for (var row : array) {
            System.arraycopy(row, 0, data, rows * width, width);
            rows++;
        }
        this.width = width;
        this.height = height;
        this.data = data;
    }

    private Matrix(double[] data, int width, int height) {
        this.data = data;
        this.width = width;
        this.height = height;
    }

    public double get(int x, int y) {
        if (x >= this.width())
            throw new IndexOutOfBoundsException(String.format("Index %d out of bounds for width %d", x, this.width()));
        if (y >= this.height())
            throw new IndexOutOfBoundsException(
                    String.format("Index %d out of bounds for height %d", y, this.height()));

        return this.data[x + y * width];
    }

    public Matrix range(int x1, int y1, int x2, int y2) {
        final int rx = Math.abs(x1 - x2);
        final int ry = Math.abs(y1 - y2);

        Matrix res = new Matrix(rx, ry);

        for (int y = 0; y < ry; y++)
            for (int x = 0; x < rx; x++)
                res.set(x, y, this.get(x + x1, y + y1));

        return res;
    }

    public void set(int x, int y, double value) {
        if (x >= this.width())
            throw new IndexOutOfBoundsException(String.format("Index %d out of bounds for width %d", x, this.width()));
        if (y >= this.height())
            throw new IndexOutOfBoundsException(
                    String.format("Index %d out of bounds for height %d", y, this.height()));

        this.data[x + y * width] = value;
    }

    public int width() {
        return this.width;
    }

    public int height() {
        return this.height;
    }

    public static Matrix identity(int n) {
        double[] data = new double[n * n];
        for (int i = 0; i < n; i++)
            data[i + i * n] = 1.;
        return new Matrix(data, n, n);
    }

    public Matrix clone() {
        return new Matrix(this.data.clone(), width, height);
    }

    public void fill(double value) {
        for (int i = 0; i < this.data.length; i++)
            data[i] = value;
    }

    // ––––––––––––––––––––––––––––––––
    private static void elementwiseDimensionAssertion(Matrix m1, Matrix m2, String operation)
            throws DimensionsDoNotMatch {
        if (m1.width != m2.width || m1.height != m2.height)
            throw new DimensionsDoNotMatch(
                    String.format("(%d, %d) and (%d, %d) in operation %s", m1.width, m1.height, m2.width, m2.height,
                            operation));
    }

    private void elementwiseUnchecked(Matrix other, BiFunction<Double, Double, Double> function) {
        for (int i = 0; i < this.data.length; i++)
            this.data[i] = function.apply(this.data[i], other.data[i]);
    }

    private void elementwiseUnchecked(Function<Double, Double> function) {
        for (int i = 0; i < this.data.length; i++)
            this.data[i] = function.apply(this.data[i]);
    }

    public Matrix transpose() {
        Matrix res = new Matrix(this.height(), this.width());
        for (int i = 0; i < res.height(); i++)
            for (int j = 0; j < res.width(); j++)
                res.set(j, i, this.get(i, j));
        return res;
    }

    // –––––––––– MATMUL ––––––––––––
    public static Matrix matmul(Matrix m1, Matrix m2) {
        if (m1.width != m2.height)
            throw new DimensionsDoNotMatch(
                    String.format("(%d, %d) and (%d, %d) in operation matmul", m1.width, m1.height, m2.width,
                            m2.height));

        Matrix res = new Matrix(m2.width, m1.height);

        for (int k = 0; k < m1.height; k++)
            for (int j = 0; j < m1.width; j++)
                for (int i = 0; i < m2.width; i++)
                    res.set(i, k, res.get(i, k) + m1.get(j, k) * m2.get(i, j));

        return res;
    }

    // –––––––––– ADDITION ––––––––––

    public Matrix add(Matrix other) throws DimensionsDoNotMatch {
        elementwiseDimensionAssertion(this, other, "add");
        Matrix res = this.clone();
        res.addAssign(other);
        return res;
    }

    public Matrix add(double value) {
        Matrix res = this.clone();
        res.addAssign(value);
        return res;
    }

    public void addAssign(Matrix other) throws DimensionsDoNotMatch {
        elementwiseDimensionAssertion(this, other, "addAssign");
        this.elementwiseUnchecked(other, (a, b) -> a + b);
    }

    public void addAssign(double value) {
        this.elementwiseUnchecked((a) -> a + value);
    }

    // –––––––––– SUBTRACTION ––––––––––

    public Matrix sub(Matrix other) throws DimensionsDoNotMatch {
        elementwiseDimensionAssertion(this, other, "sub");
        Matrix res = this.clone();
        res.subAssign(other);
        return res;
    }

    public Matrix sub(double value) {
        return this.add(-value);
    }

    public void subAssign(Matrix other) throws DimensionsDoNotMatch {
        elementwiseDimensionAssertion(this, other, "subAssign");
        this.elementwiseUnchecked(other, (a, b) -> a - b);
    }

    public void subAssign(double value) {
        this.addAssign(-value);
    }

    // –––––––––– MULTIPLICATION ––––––––––

    public Matrix mul(Matrix other) throws DimensionsDoNotMatch {
        elementwiseDimensionAssertion(this, other, "mul");
        Matrix res = this.clone();
        res.mulAssign(other);
        return res;
    }

    public Matrix mul(double value) {
        Matrix res = this.clone();
        res.mulAssign(value);
        return res;
    }

    public void mulAssign(Matrix other) throws DimensionsDoNotMatch {
        elementwiseDimensionAssertion(this, other, "mulAssign");
        this.elementwiseUnchecked(other, (a, b) -> a * b);
    }

    public void mulAssign(double value) {
        this.elementwiseUnchecked((a) -> a * value);
    }

    // –––––––––– DIVISION ––––––––––

    public Matrix div(Matrix other) throws DimensionsDoNotMatch {
        elementwiseDimensionAssertion(this, other, "div");
        Matrix res = this.clone();
        res.divAssign(other);
        return res;
    }

    public Matrix div(double value) {
        Matrix res = this.clone();
        res.divAssign(value);
        return res;
    }

    public void divAssign(Matrix other) throws DimensionsDoNotMatch {
        elementwiseDimensionAssertion(this, other, "divAssign");
        this.elementwiseUnchecked(other, (a, b) -> a / b);
    }

    public void divAssign(double value) {
        this.elementwiseUnchecked((a) -> a / value);
    }

    @Override
    public String toString() {
        int rowChars = this.width * 3;
        var builder = new StringBuilder(rowChars * this.height);
        for (int y = 0; y < this.height; y++) {
            builder.append("[");
            for (int x = 0; x < this.width; x++) {
                double val = this.get(x, y);
                builder.append(String.format("%.3f", val));
                if (x != this.width - 1)
                    builder.append(", ");
            }
            builder.append("]\n");
        }
        return builder.toString();
    }

    public static void main() {
        Matrix a = new Matrix(new double[][] {
                { 1, 2, 3, 4 },
                { 2, 3, 4, 5 },
                { 3, 4, 5, 6 }
        });

        System.out.println(a.range(1, 1, 4, 3));
    }
}
