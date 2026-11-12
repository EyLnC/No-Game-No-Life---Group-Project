import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.Random;

public class Team7_SnakeAndLadder extends JFrame {
	// ==========================================
	// 1. 게임 전역 상수 및 변수 정의 (필드 변수)
	// ==========================================
	private final int BOARD_SIZE = 10;
	private final JButton[] spaces = new JButton[101]; // 1~100번 칸을 시각적으로 나타낼 버튼 배열
	private final int[] boardEvents = new int[101];    // 뱀과 사다리의 맵 데이터 (0: 이벤트 없음, 그 외: 이동할 목적지 칸 번호)

	// 플레이어 위치 정보 (index 0: 1번 플레이어, index 1: 2번 플레이어)
	private final int[] playerPositions = {1, 1}; 
	private int currentTurn = 0; // 현재 턴 (0: 플레이어1 차례, 1: 플레이어2 차례)

	// 주사위 텍스트 표현을 위한 유니코드 배열, 물론 이미지화일을 사용해도 됨 
	private final String[] diceIcons = {"⚀", "⚁", "⚂", "⚃", "⚄", "⚅"};

	// GUI 컴포넌트 선언
	private JLabel statusLabel;       // 게임의 진행 상태를 알리는 메시지 레이블
	private JLabel diceLabel;         // 주사위 눈 모양을 크게 띄워줄 레이블
	private JButton rollButton;       // 주사위를 굴리는 버튼
	private JTextArea infoTextArea;   // 우측 뱀/사다리 위치 정보 표시창
	private JTextArea chatTextArea;   // [확장용] 채팅 메시지가 기록될 로그 창
	private JTextField chatInputField; // [확장용] 사용자가 채팅을 입력할 텍스트 필드

	// ==========================================
	// 2. 생성자 및 초기화 (프로그램의 시작점)
	// ==========================================
	public Team7_SnakeAndLadder() {
		// 기본 창 설정
		setTitle("[Team7]뱀과 사다리 보드게임-테스트용 ver.");
		setSize(1100, 900); // 채팅창 추가를 고려해 세로 크기를 조금 확장
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setLayout(new BorderLayout());

		// [모듈 1] 맵 데이터 (뱀과 사다리 위치) 생성 및 세팅
		setupBoardEvents();

		// [모듈 2] 메인 게임판(10x10) 레이아웃 생성
		JPanel boardPanel = new JPanel(new GridLayout(BOARD_SIZE, BOARD_SIZE));
		createBoardUI(boardPanel);
		add(boardPanel, BorderLayout.CENTER);

		// [모듈 3] 우측 가이드 맵 패널 생성
		JPanel rightPanel = createRightInfoPanel();
		add(rightPanel, BorderLayout.EAST);

		// [모듈 4] 하단 컨트롤러 및 채팅 패널 생성
		JPanel bottomPanel = createBottomControlPanel();
		add(bottomPanel, BorderLayout.SOUTH);

		// 게임 시작 시점의 플레이어 말 위치 동기화
		updatePlayerUI();
		setVisible(true);
	}

	// ==========================================
	// 3. 기능별 모듈 메서드 구현 (Team7 학생들이 분석/수정할 영역)
	// ==========================================


	//[추가확장/코드수정 후보 1] 뱀과 사다리 배치 알고리즘
	//	  기본값은 고정이지만, 여러분들이 Random 클래스를 활용해서 
	//	  매 게임마다 뱀과 사다리가 랜덤한 칸에 배치되도록 수정할 수 있어요.
	//	 
	private void setupBoardEvents() {
		// [힌트] 배열의 인덱스는 '현재 발판 번호', 저장되는 값은 '이동할 목적지 번호'입니다.
		// 사다리 세팅: 목적지가 현재 번호보다 커야 합니다.

		boardEvents[2] = 22;
		boardEvents[8] = 26;
		boardEvents[15] = 29;
		boardEvents[50] = 75;
		boardEvents[70] = 91;

		// 뱀 세팅: 목적지가 현재 번호보다 작아야 합니다.
		boardEvents[9] = 5;
		boardEvents[17] = 12;
		boardEvents[40] = 34;
		boardEvents[62] = 42;
		boardEvents[88] = 60;

		// TODO: 기존 고정 값을 지우고 중복되지 않는 랜덤 사다리 5개, 뱀 5개를 자동 생성해 보세요.
	}

	//[추가확장/코드수정 후보 2] 지그재그 형태로 버튼 배치하기	
	//	아래 중복되는 반복문이 거슬리죠?
	//  메소드로 변경해보세요.
	private void createBoardUI(JPanel panel) {
		for (int row = BOARD_SIZE - 1; row >= 0; row--) {
			if (row % 2 == 1) {
				// 홀수 행: 왼쪽 -> 오른쪽 방향으로 번호 배치
				for (int col = 0; col < BOARD_SIZE; col++) {
					int num = row * BOARD_SIZE + col + 1;
					makeBoardButton(panel, num);
				}
			} else {
				// 짝수 행: 오른쪽 -> 왼쪽 방향으로 번호 배치
				for (int col = BOARD_SIZE - 1; col >= 0; col--) {
					int num = row * BOARD_SIZE + col + 1;
					makeBoardButton(panel, num);
				}
			}
		}
	}

	//[추가확장/코드수정 후보 3] 100개의 버튼생성 배치 모듈.	
	//	각각의 칸(1~100)을 구성하는 버튼 객체를 생성하고 색상을 부여하는 메서드
	//	역시 중복코드가 거슬려요. 색상변경은 자유입니다!
	
	private void makeBoardButton(JPanel panel, int num) {
		spaces[num] = new JButton(String.valueOf(num));
		//spaces[num].setEnabled(false); // 말이 이동할 때 텍스트와 색상만 바꾸므로 버튼 자체 클릭은 비활성화합니다.
		spaces[num].setFont(new Font("Arial", Font.BOLD, 12));
		spaces[num].setForeground(Color.DARK_GRAY);

		// 해당 칸에 이벤트(뱀/사다리)가 있는지 검사하여 배경색 지정
		if (boardEvents[num] > 0) {
			if (boardEvents[num] > num) {
				spaces[num].setBackground(new Color(220, 245, 220)); // 사다리칸: 연초록
				spaces[num].setText(num + " ▲");
			} else {
				spaces[num].setBackground(new Color(255, 230, 200)); // 뱀칸: 연주황
				spaces[num].setText(num + " ▼");
			}
		} else {
			spaces[num].setBackground(Color.WHITE); // 일반칸: 흰색
		}
		panel.add(spaces[num]);
	}
	
	//
	//뱀과 사다리 위치를 안내하는 패널과 TextArea
	//
	private JPanel createRightInfoPanel() {
		JPanel panel = new JPanel(new BorderLayout());
		panel.setBorder(BorderFactory.createTitledBorder(" 뱀▼ & 사다리▲ 위치 안내"));
		panel.setPreferredSize(new Dimension(280, 0));

		infoTextArea = new JTextArea();
		infoTextArea.setEditable(false);
		infoTextArea.setFont(new Font("맑은 고딕", Font.PLAIN, 15));
		infoTextArea.setBackground(new Color(250, 250, 250));

		// 텍스트 세팅 호출
		refreshInfoPanelText();

		JScrollPane scrollPane = new JScrollPane(infoTextArea);
		panel.add(scrollPane, BorderLayout.CENTER);
		return panel;
	}

	//[추가확장/코드수정 후보 4]boardEvents 배열의 상태를 읽어서 리스트로 출력하는 메소드
	//	 중복코드를 정리하고, 출력 포맷을 수정하세요.
	private void refreshInfoPanelText() {
		StringBuilder sb = new StringBuilder();

		sb.append("=======================\n");
		sb.append(" [사다리 리스트]\n");
		sb.append("=======================\n");
		for (int i = 1; i <= 100; i++) {
			if (boardEvents[i] > 0 && boardEvents[i] > i) {
				sb.append(String.format(" %2d번-> %2d번 칸으로 Up↑\n", i, boardEvents[i]));
			}
		}

		sb.append("\n=======================\n");
		sb.append(" [뱀 리스트]\n");
		sb.append("=======================\n");
		for (int i = 1; i <= 100; i++) {
			if (boardEvents[i] > 0 && boardEvents[i] < i) {
				sb.append(String.format(" %2d번-> %2d번 칸으로 Down↓\n", i, boardEvents[i]));
			}
		}
		infoTextArea.setText(sb.toString());
	}

	//	
	//	하단의 게임 조작부(주사위) 및 채팅창 패널을 조립하는 복합 UI 메서드
	//	[추가확장/코드수정 후보 5] 화면 하단부 미리 작성된 채팅공간에  채팅기능을 붙여보세요.
	//
	private JPanel createBottomControlPanel() {
		JPanel mainBottomPanel = new JPanel(new BorderLayout());
		mainBottomPanel.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));
		mainBottomPanel.setBackground(new Color(245, 245, 245));

		// 1) 상단 플레이어 상태 알림 메시지
		statusLabel = new JLabel("*플레이어 1 (파란색) 차례입니다! 주사위를 굴리세요.");
		statusLabel.setFont(new Font("맑은 고딕", Font.BOLD, 15));
		statusLabel.setForeground(Color.BLUE);
		mainBottomPanel.add(statusLabel, BorderLayout.NORTH);

		// 2) 주사위 그래픽 및 굴리기 버튼 패널
		JPanel diceControlPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 5));
		diceControlPanel.setOpaque(false);

		diceLabel = new JLabel("🎲", SwingConstants.CENTER);
		diceLabel.setFont(new Font("Segoe UI Symbol", Font.PLAIN, 55)); // 유니코드 주사위 폰트

		rollButton = new JButton("주사위 굴리기");
		rollButton.setFont(new Font("맑은 고딕", Font.BOLD, 16));
		rollButton.setPreferredSize(new Dimension(140, 45));

		//기본 리스터넌 람다식으로 한 줄!
		rollButton.addActionListener(e -> handleDiceRoll());
		// 람다식 대신 익명 클래스로 리스너 장착
//		rollButton.addActionListener(new ActionListener() {
//			@Override
//			public void actionPerformed(ActionEvent e) {
//				handleDiceRoll(); // 핵심 주사위 게임 로직 분리 호출
//			}
//		});

		diceControlPanel.add(diceLabel);
		diceControlPanel.add(rollButton);
		mainBottomPanel.add(diceControlPanel, BorderLayout.CENTER);

		//[추가확장 기능 후보 3] 화면 하단부 미리 디자인된 채팅방 인터페이스 공간
		// 배치를 위한 레이아웃은 편의상 BoardLayout을 적용했어요
		// 채팅 메시지를 입력하고 메시지를 출력하는 공간을 만들어 두었으니
		// 서버소켓과 클라이언트 기능을 구현한 후 연결해보세요~!
		JPanel chatPanel = new JPanel(new BorderLayout());
		chatPanel.setBorder(BorderFactory.createTitledBorder(">>> 실시간 채팅창 <<< (네트워크 소켓기능을 추가해서 만들어보세요)"));
		chatPanel.setPreferredSize(new Dimension(0, 150));

		chatTextArea = new JTextArea();   //채팅 메시지가 표시되는 영역
		chatTextArea.setEditable(false);
		chatTextArea.setBackground(Color.WHITE);
		JScrollPane chatScroll = new JScrollPane(chatTextArea);

		JPanel chatInputPanel = new JPanel(new BorderLayout());
		chatInputField = new JTextField();	//채팅 메시지를 작성하는 영역	
		JButton sendButton = new JButton("전송");

		// 전송 버튼 클릭 시 동작할 익명 리스너
		ActionListener chatSendListener = new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent e) {
				executeSendMessage(); // 채팅 전송 로직 호출
			}
		};
		chatInputField.addActionListener(chatSendListener); // 엔터키 처리
		sendButton.addActionListener(chatSendListener);     // 클릭 처리

		chatInputPanel.add(chatInputField, BorderLayout.CENTER);
		chatInputPanel.add(sendButton, BorderLayout.EAST);

		chatPanel.add(chatScroll, BorderLayout.CENTER);
		chatPanel.add(chatInputPanel, BorderLayout.SOUTH);
		mainBottomPanel.add(chatPanel, BorderLayout.SOUTH);

		return mainBottomPanel;
	}

	// [추가확장/코드수정 후보 6] : 3명이상의 플레이어가 게임을 할 수 있도록 수정할 수 있습니다.
	//	 주사위를 굴렸을 때의 수학적 계산 및 게임 규칙을 처리하는 핵심 비즈니스 로직 메서드
	//	
	private void handleDiceRoll() {
		Random rand = new Random();
		int diceValue = rand.nextInt(6) + 1; // 1~6 무작위 추출

		// 주사위 유니코드 아이콘 변경 변경 (배열 인덱스는 0부터 시작하므로 -1)
		diceLabel.setText(diceIcons[diceValue - 1]);

		int activePlayer = currentTurn; // 0 또는 1
		int currentPos = playerPositions[activePlayer];
		int nextPosition = currentPos + diceValue;

		String logMessage = "P" + (activePlayer + 1) + " 주사위: " + diceValue + " -> ";
		
		// 규칙 1: 100을 넘어가면 이동 불가 규칙
		if (nextPosition > 100) {
			logMessage += "100 돌파 불가능! 기회를 다음 플레이어에게 넘깁니다.";
		} else {
			playerPositions[activePlayer] = nextPosition;
			logMessage += nextPosition + "번 칸";
			
			// 규칙 2: 도착한 칸에 뱀이나 사다리 함정이 있는지 확인
			if (boardEvents[nextPosition] > 0) {
				int target = boardEvents[nextPosition];
				if (target > nextPosition) {
					logMessage += "... Wow! 사다리에 탑승하여 " + target + "번으로 Up";
				} else {
					logMessage += "... Ups! 뱀을 만나 " + target + "번으로 Down";
				}
				playerPositions[activePlayer] = target; // 실제 최종 위치 이동
			}
		}
		// 비즈니스 로직 처리가 끝났으므로 0.5초 대기 후 화면 UI 리프레시 업데이트. 시간은 조정하세요.
		try {
			Thread.sleep(500);
		} catch (InterruptedException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
		}		
		updatePlayerUI();
		
		// 규칙 3: 승리 조건 검사
		if (playerPositions[activePlayer] == 100) {
			statusLabel.setText("🎉 플레이어 " + (activePlayer + 1) + " 최종 승리!!! 게임이 종료되었습니다.");
			statusLabel.setFont(new Font("맑은 고딕", Font.BOLD, 18));
			statusLabel.setForeground(Color.RED);
			rollButton.setEnabled(false); // 주사위 중단
			return;
		}
//		// 턴 교대 연산 (0 -> 1 -> 0 -> 1)
		currentTurn = (currentTurn == 0) ? 1 : 0;
		String nextPlayerText = " |   다음 차례 -> 플레이어 " + (currentTurn + 1);
//		// 안내 레이블 업데이트 및 플레이어 구별 색상 세팅
		statusLabel.setText(logMessage + nextPlayerText);
		statusLabel.setForeground(currentTurn == 0 ? Color.BLUE : new Color(220, 20, 60));
	}
	
	// [추가확장/코드수정 후보 7] : 보드판의 색상과 버튼 텍스트를 현재 플레이어들의 위치 배열(playerPositions)와 동기화하는 UI모듈
	// 플레이어가 추가된다면 바뀌어야 합니다. 역시 중복코드들을 많이 보이죠!  위에 있는 makeBoardButton()에서도 보았던 코드입니다.
	// 메소드를 만들어 호출해서요~
	private void updatePlayerUI() {
		// 우선 모든 칸을 순회하며 캐릭터 흔적을 지우고 맵 원래 상태로 초기화
		for (int i = 1; i <= 100; i++) {
			if (boardEvents[i] > 0) {
				spaces[i].setBackground(boardEvents[i] > i ? new Color(220, 245, 220) : new Color(255, 230, 200));
				spaces[i].setText(i + (boardEvents[i] > i ? "▲ " : " ▼"));
			} else {
				spaces[i].setBackground(Color.WHITE);
				spaces[i].setText(String.valueOf(i));
			}
		}
		int p1 = playerPositions[0];
		int p2 = playerPositions[1];
		// 플레이어 말 위치 시각화 (두 유저가 겹쳤을 때와 따로 있을 때 처리)
		if (p1 == p2) {
			spaces[p1].setBackground(new Color(180, 150, 255)); // 겹치면 혼합색(보라) 표시
			spaces[p1].setText(p1 + " [P1+P2]");
		} else {
			spaces[p1].setBackground(new Color(135, 206, 250)); // 플레이어 1: 하늘색
			spaces[p1].setText(p1 + " [P1]");
			spaces[p2].setBackground(new Color(255, 182, 193)); // 플레이어 2: 핑크색
			spaces[p2].setText(p2 + " [P2]");
		}
	}
	
	
	// [추가확장/코드수정 후보 8] : 채팅 메시지 전송 처리 단독 메서드
	//	현재는 자기 화면에만 추가(Local)되지만, 나중에 네트워킹(Socket, DataOutputStream)을 추가한 후
	//	이곳에 서버로 데이터를 전송하는 스트림 전송 로직을 작성하면 됩니다.	//	  
	private void executeSendMessage() {
		String text = chatInputField.getText().trim();
		if (!text.isEmpty()) {
			// 본인 화면에 먼저 출력
			String sender = "플레이어 " + (currentTurn == 0 ? "2" : "1"); // 주사위를 던진 직후 턴이 바뀌므로 역산 처리
			appendChatLog("[" + sender + "]: " + text);
			// TODO: 소켓 통신을 구현하고, 이곳에 PrintWriter나 DataOutputStream을 사용해
			// 상대방 클라이언트 서버로 문자열 패킷을 전송하는 로직을 채워 넣으세요.
			
			
			chatInputField.setText(""); // 입력 칸 초기화
		}
	}
	
	//
	//	 외부(예: 네트워크 수신 스레드 등)에서 새로운 채팅 내용이 수신되었을 때
	//	 로그 창에 문자열을 아래로 한 줄씩 추가하고 스크롤을 맨 아래로 내려주는 편의성 메서드	 
	public void appendChatLog(String message) {
		chatTextArea.append(message + "\n");
		// 채팅이 길어질 경우 자동으로 스크롤을 가장 하단으로 배치
		chatTextArea.setCaretPosition(chatTextArea.getDocument().getLength());
	}
	// ==========================================
	// 4. 프로그램 메인 메서드 실행부
	// ==========================================
	public static void main(String[] args) {
		// GUI 프로그램의 안정적인 스레드 실행을 위한 Swing invokeLater 구조 사용
		SwingUtilities.invokeLater(new Runnable() {
			@Override
			public void run() {
				new Team7_SnakeAndLadder();
			}
		});
	}
}
