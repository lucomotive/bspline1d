public class Point {

    public double x;
    public double y;

    public Point(double x, double y) {
        this.x = x;
        this.y = y;
    }

    @Override
    public String toString() {
        return String.format("(%.4f, %.4f)", x, y);
    }

    public Point mul(double a) {
        return new Point(this.x * a, this.y * a);
    }

    public Point mul(Point o) {
        return new Point(this.x * o.x, this.y * o.y);
    }

    public Point add(Point o) {
        return new Point(this.x + o.x, this.y + o.y);
    }

    public void addAssign(Point o) {
        this.x += o.x;
        this.y += o.y;
    }

    public void mulAssign(Point o) {
        this.x *= o.x;
        this.y *= o.y;
    }
}
