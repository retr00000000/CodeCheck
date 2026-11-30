public class PositiveSum {
    static int sumPositive(int[] values) {
        int total = 0;
        for (int value : values) {
            if (value > 0) {
                total += value;
            }
        }
        return total;
    }

    public static void main(String[] args) {
        System.out.println(sumPositive(new int[]{4, -2, 7}));
    }
}
