// Extra ready-made assignments a lecturer can add to a course with one click (course page →
// "Add a ready-made example assignment"), next to the three from the demo class.
// Same shape as the assignments in demo.json. No solutions are stored here: the repository is public.

// a√b means a × √b. Only 5√100 = 50 goes to the Computer Science HOC.
const HOC_RESULTS = [
  ['5*sqrt(5)', '11.18', false],
  ['5*sqrt(10)', '15.81', false],
  ['5*sqrt(100)', '50.00', true],
  ['6*sqrt(9)', '18.00', false],
  ['6*sqrt(8)', '16.97', false],
  ['6*sqrt(7)', '15.87', false],
];

function hocOutput(csHoc, seHoc) {
  return HOC_RESULTS
    .map(([expression, result, toCs]) => `${expression} = ${result} -> ${toCs ? `Computer Science HOC: ${csHoc}` : `Software Engineering HOC: ${seHoc}`}`)
    .join('\n');
}

const hocTest = (name, csHoc, seHoc, hidden) => ({
  name, input: `${csHoc}\n${seHoc}`, expected: hocOutput(csHoc, seHoc), points: 2, hidden,
});

export const EXTRA_EXAMPLES = [
  {
    id: 'hoc-square-roots',
    title: 'HOC square roots (COS assignment)',
    instructions: `In maths, 5√5 means 5 × √5: five times the square root of 5.

Write a class with a method that works out a√b, and use it for:
    5√5, 5√10, 5√100, 6√9, 6√8 and 6√7

If a result is exactly 50, assign it to the Computer Science HOC.
Otherwise, display the result with the Software Engineering HOC's name.

INPUT: two lines.
    Line 1: the name of the Computer Science HOC
    Line 2: the name of the Software Engineering HOC

OUTPUT: one line per calculation, in the order above, with the result to 2 decimal places.
For example, if the HOCs are Tunde Bello (CS) and Amaka Obi (SE), the first and third lines are:
    5*sqrt(5) = 11.18 -> Software Engineering HOC: Amaka Obi
    5*sqrt(100) = 50.00 -> Computer Science HOC: Tunde Bello

Tips: Math.sqrt(10) is the square root of 10, and String.format("%.2f", x) writes x with 2 decimal places.`,
    starterCode: `import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        String csHocName = in.nextLine();
        String seHocName = in.nextLine();

        // Write a class and a method that work out a√b (a times the square root of b),
        // then use them for 5√5, 5√10, 5√100, 6√9, 6√8 and 6√7.
    }
}
`,
    timeLimitMs: 2000,
    comparisonMode: 'IGNORE_TRAILING_SPACES',
    tests: [
      hocTest('Example: Tunde and Amaka', 'Tunde Bello', 'Amaka Obi', false),
      hocTest('Example: Chinedu and Zainab', 'Chinedu Okafor', 'Zainab Musa', false),
      hocTest('Other names', 'Emeka Johnson', 'Fatima Bello', true),
      hocTest('One-word names', 'Tobi', 'Kemi', true),
      hocTest('Hyphenated name', 'Ngozi Adeyemi-Cole', 'Ibrahim Sani', true),
    ],
  },
];
