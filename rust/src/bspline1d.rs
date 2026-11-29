use std::{
    fmt::{Debug, Display},
    ops::{AddAssign, MulAssign},
    range::Range,
    slice::Windows,
};

use nalgebra::*;
use num::{Float, NumCast};

#[derive(Debug)]
pub(super) struct BSpline1D<D: Float> {
    points: Matrix2xX<D>,
    knots: Vec<D>,
    p: u16,
}

impl<D: Scalar + Float> BSpline1D<D> {
    pub(super) fn new(points: Matrix2xX<D>, knots: Vec<D>, p: u16) -> Result<Self, String> {
        if knots.len() != points.ncols() + p as usize + 1 {
            return Err("assertion n(knots) = n(points) + p + 1 failed.".into());
        }

        if !knots.iter().is_sorted() {
            return Err("Knots must be in non descending order".into());
        }

        Ok(Self { points, knots, p })
    }

    fn basis(&self, t: D) -> Vec<D> {
        let n = self.points.ncols();
        let m = self.knots.len();

        let mut b: Vec<D> = (0..m - 1)
            .map(|i| {
                if self.knots[i] <= t && t < self.knots[i + 1] {
                    D::one()
                } else {
                    D::zero()
                }
            })
            .collect();

        for d in 1..=self.p as usize {
            for i in 0..(m - 1 - d) {
                let d1 = self.knots[i + d] - self.knots[i];
                let d2 = self.knots[i + d + 1] - self.knots[i + 1];

                let left = if d1 > D::zero() {
                    (t - self.knots[i]) / d1 * b[i]
                } else {
                    D::zero()
                };
                let right = if d2 > D::zero() {
                    (self.knots[i + d + 1] - t) / d2 * b[i + 1]
                } else {
                    D::zero()
                };
                b[i] = left + right;
            }
        }

        b.truncate(n);
        b
    }

    pub(super) fn solve(&self, samples: usize) -> MatrixXx2<D>
    where
        D: Scalar + Display + AddAssign + MulAssign,
    {
        let n = self.points.ncols();
        let mut w = DMatrix::zeros(samples + 1, n);

        let t0 = self.knots[self.p as usize];
        let t1 = self.knots[n];

        for y in 0..samples {
            let t = t0 + (t1 - t0) * D::from(y).unwrap() / D::from(samples).unwrap();
            let row = self.basis(t);
            for x in 0..n {
                w[(y, x)] = row[x];
            }
        }

        let mut res = w * self.points.transpose();
        res.row_mut(samples)
            .tr_copy_from(&self.points.column(n - 1));

        res
    }

    fn multiplicity(knots: &[D], value: D, eps: D) -> usize {
        knots.iter().filter(|&&d| (d - value).abs() <= eps).count()
    }
    fn find_span(knots: &[D], value: D) -> Option<usize> {
        knots
            .array_windows::<2>()
            .position(|&[d, next]| value >= d && value < next)
    }
    pub(super) fn extract(&self) -> Vec<DMatrix<D>>
    where
        D: Scalar + Display + AddAssign + MulAssign,
    {
        let p = self.p as usize;
        let mut knots = self.knots.clone();
        let inner_knots: Vec<D> = knots
            .iter()
            .cloned()
            .skip(self.p as usize + 1)
            .take(self.knots.len() - (self.p as usize + 1) * 2)
            .collect();

        let n = self.points.ncols();
        let mut t: DMatrix<D> = DMatrix::identity(n, n);

        for u in inner_knots {
            while Self::multiplicity(&knots, u, D::epsilon()) < p {
                let k = Self::find_span(&knots, u).unwrap();
                let mut t_n = DMatrix::zeros(t.ncols(), t.ncols() + 1);

                for i in 0..t.ncols() + 1 {
                    if i <= k - p {
                        t_n[(i, i)] = D::one();
                    } else if i <= k - 1 {
                        let a = (u - knots[i]) / (knots[i + p] - knots[i]);
                        t_n[(i, i)] = a;
                        t_n[(i - 1, i)] = D::one() - a;
                    } else {
                        t_n[(i - 1, i)] = D::one();
                    }
                }

                t = t * t_n;
                knots.insert(k, u);
            }
        }

        let non_zero_spans: Vec<usize> = self
            .knots
            .array_windows::<2>()
            .enumerate()
            .filter_map(|(i, &[k, next])| (k < next).then_some(i))
            .collect();

        non_zero_spans
            .iter()
            .enumerate()
            .map(|(e, span)| t.view((span - p, p * e), (p + 1, p + 1)).into())
            .collect()
    }

    pub(super) fn binom(n: usize, k: usize) -> D {
        (0..k).fold(D::one(), |acc, i| {
            acc * NumCast::from(n - i).unwrap() / NumCast::from(i + 1).unwrap()
        })
    }

    fn bernstein(&self, xi: D) -> DVector<D> {
        let p = self.p as usize;
        let data = (0..=p)
            .map(|i| Self::binom(p, i) * xi.powi(i as i32) * (D::one() - xi).powi((p - i) as i32))
            .collect();
        DVector::from_vec(data)
    }
}

#[cfg(test)]
mod tests {
    use std::time::Instant;

    use nalgebra::*;

    use super::BSpline1D;

    fn setup_solver() -> BSpline1D<f32> {
        let points = Matrix2xX::from_column_slice(
            [[0., 0.], [1., 2.], [2., 3.], [3., 7.], [4., 4.]].as_flattened(),
        );
        let knots = vec![0., 0., 0., 1., 2., 3., 3., 3.];
        let p = 2;

        let solver: Result<BSpline1D<_>, String> = BSpline1D::new(points, knots, p);
        match solver {
            Ok(s) => s,
            Err(m) => panic!("{}", m),
        }
    }

    #[test]
    fn solve() {
        let solver = setup_solver();

        let c = 10;
        let before = Instant::now();
        let samples = solver.solve(c);
        let stop = before.elapsed();
        println!("{}", samples);
        println!("Took: {:?}", stop);
    }

    #[test]
    fn extract() {
        let solver = setup_solver();

        let before = Instant::now();
        let c = solver.extract();
        let stop = before.elapsed();
        println!("Took: {:?}", stop);

        let b = solver.bernstein(0.5);
        for (e, ce) in c.into_iter().enumerate() {
            let n = ce * b.clone();

            println!("N^{} = {}", e + 1, n);
            //println!("Sum = {}", n.iter().sum::<f32>());
        }
    }
}
