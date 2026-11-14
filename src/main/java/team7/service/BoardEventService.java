package team7.service;

//[추가확장/코드수정 후보 1] 뱀과 사다리 배치 알고리즘
	//	  기본값은 고정이지만, 여러분들이 Random 클래스를 활용해서 
	//	  매 게임마다 뱀과 사다리가 랜덤한 칸에 배치되도록 수정할 수 있어요.
	//	 
    // [힌트] 배열의 인덱스는 '현재 발판 번호', 저장되는 값은 '이동할 목적지 번호'입니다.
		
public class BoardEventService {
    public static final int BOARD_CELLS = 100; //isn't gui the one creating the board cells, shoudld I receive it from it?

    public int[] createBoardEvents(){
        int[] events = new int[BOARD_CELLS+1]; 

        // 사다리 세팅: 목적지가 현재 번호보다 커야 합니다.

		events[2] = 22;
		events[8] = 26;
		events[15] = 29;
		events[50] = 75;
		events[70] = 91;

		// 뱀 세팅: 목적지가 현재 번호보다 작아야 합니다.
		events[9] = 5;
		events[17] = 12;
		events[40] = 34;
		events[62] = 42;
		events[88] = 60;

        return events;
        // TODO: 기존 고정 값을 지우고 중복되지 않는 랜덤 사다리 5개, 뱀 5개를 자동 생성해 보세요.
	
    }

}