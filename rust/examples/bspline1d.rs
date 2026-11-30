use std::time::Instant;

use bspline::BSpline1D;
use nalgebra::*;

fn main() {
    println!(
        "Command: {}",
        "cargo run --example bspline1d --release > results.txt"
    );

    let points = Matrix2xX::from_column_slice(
        [[0., 0.], [1., 2.], [2., 3.], [3., 7.], [4., 4.]].as_flattened(),
    );
    let knots = vec![0., 0., 0., 1., 2., 3., 3., 3.];
    let p = 2;

    let solver = BSpline1D::new(points, knots, p);
    let solver = match solver {
        Ok(s) => s,
        Err(m) => panic!("{}", m),
    };

    // ---------- SOLVE ----------
    println!("{} SOLVE {}", "-".repeat(20), "-".repeat(20));

    let sample_size = 10;
    let t_solve = Instant::now();
    let samples = solver.solve(sample_size);
    let t_solve = t_solve.elapsed();

    println!("Samples = {}", samples);
    println!("Solve took: {:?}", t_solve);

    // ---------- EXTRACT ----------
    println!("{} EXTRACT {}", "-".repeat(20), "-".repeat(20));
    let t_extract = Instant::now();
    let c = solver.extract();
    let t_extract = t_extract.elapsed();

    let b = solver.bernstein(0.5);
    println!("B = {}", b);
    println!("{}", "-".repeat(20));

    for (e, ce) in c.into_iter().enumerate() {
        println!("C^{} = {}", e + 1, ce);

        let n = ce * b.clone();
        println!("N^{} = {}", e + 1, n);

        println!("{}", "-".repeat(20));
    }
    println!("Extraction took: {:?}", t_extract);
}
