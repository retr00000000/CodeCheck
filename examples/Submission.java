public class Submission {
    static int sumPositive(int[] values) {
        // Отрицательные значения в сумму не входят.
        int total = 0;
        for (int value : values) {
            if (value > 0) {
                total += value;
            }
        }
        return total;
    }

    public static void main(String[] args) {
        int[] data = {3, -5, 8};
        System.out.println("Результат: " + sumPositive(data));
    }
}
