import {
  ApiOutlined,
  CloudServerOutlined,
  DatabaseOutlined,
  FireOutlined,
  MessageOutlined,
  PlayCircleOutlined,
  PlusOutlined,
  RadarChartOutlined,
  ReadOutlined,
} from '@ant-design/icons'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, Button, Card, Col, Form, Input, InputNumber, Layout, List, Menu, Progress, Row, Space, Switch, Table, Tag, Typography, message } from 'antd'
import type { ColumnsType } from 'antd/es/table'
import ReactMarkdown from 'react-markdown'
import remarkGfm from 'remark-gfm'
import { useMemo, useState } from 'react'
import { api, streamChat } from './api'
import type { ChatMessage, ChatSession, HotItem, HotKeyword, Report } from './types'

const { Header, Sider, Content } = Layout
const { Title, Text, Paragraph } = Typography

type Page = 'chat' | 'keywords' | 'items' | 'reports' | 'settings'

export default function App() {
  const [page, setPage] = useState<Page>('chat')
  return (
    <Layout className="shell">
      <Sider width={248} className="side">
        <div className="brand">
          <span className="brand-mark">SA</span>
          <div>
            <strong>Super Agent</strong>
            <small>Hot intelligence workbench</small>
          </div>
        </div>
        <Menu
          mode="inline"
          selectedKeys={[page]}
          onClick={(item) => setPage(item.key as Page)}
          items={[
            { key: 'chat', icon: <MessageOutlined />, label: '智能体对话' },
            { key: 'keywords', icon: <RadarChartOutlined />, label: '关键词监控' },
            { key: 'items', icon: <FireOutlined />, label: '热点结果' },
            { key: 'reports', icon: <ReadOutlined />, label: '热点报告' },
            { key: 'settings', icon: <CloudServerOutlined />, label: '系统状态' },
          ]}
        />
      </Sider>
      <Layout>
        <Header className="topbar">
          <div>
            <Text type="secondary">AI 超级智能体 MVP</Text>
            <Title level={3}>本地开发，云端 PostgreSQL + pgvector</Title>
          </div>
          <StatusPill />
        </Header>
        <Content className="content">
          {page === 'chat' && <ChatPage />}
          {page === 'keywords' && <KeywordsPage />}
          {page === 'items' && <HotItemsPage />}
          {page === 'reports' && <ReportsPage />}
          {page === 'settings' && <SettingsPage />}
        </Content>
      </Layout>
    </Layout>
  )
}

function StatusPill() {
  const { data } = useQuery({ queryKey: ['status'], queryFn: api.status, refetchInterval: 15000 })
  return (
    <Space>
      <Tag color={data?.databaseReachable ? 'green' : 'red'} icon={<DatabaseOutlined />}>DB</Tag>
      <Tag color={data?.pgvectorReady ? 'green' : 'orange'} icon={<ApiOutlined />}>pgvector</Tag>
      <Tag color={data?.deepseekConfigured ? 'green' : 'orange'}>DeepSeek</Tag>
    </Space>
  )
}

function ChatPage() {
  const queryClient = useQueryClient()
  const [activeSession, setActiveSession] = useState<string>()
  const [draft, setDraft] = useState('')
  const [streaming, setStreaming] = useState(false)
  const [liveAnswer, setLiveAnswer] = useState('')
  const sessions = useQuery({ queryKey: ['sessions'], queryFn: api.sessions })
  const messages = useQuery({
    queryKey: ['messages', activeSession],
    queryFn: () => api.messages(activeSession!),
    enabled: Boolean(activeSession),
  })
  const createSession = useMutation({
    mutationFn: api.createSession,
    onSuccess: (session) => {
      setActiveSession(session.id)
      queryClient.invalidateQueries({ queryKey: ['sessions'] })
    },
  })

  const send = () => {
    if (!activeSession || !draft.trim()) return
    setStreaming(true)
    setLiveAnswer('')
    const text = draft.trim()
    setDraft('')
    const close = streamChat(
      activeSession,
      text,
      (chunk) => setLiveAnswer((value) => value + chunk),
      () => {
        setStreaming(false)
        close()
        Promise.all([
          queryClient.invalidateQueries({ queryKey: ['messages', activeSession] }),
          queryClient.invalidateQueries({ queryKey: ['sessions'] }),
        ]).finally(() => setLiveAnswer(''))
      },
    )
  }

  const savedMessages = messages.data ?? []
  const showLiveAnswer = Boolean(
    liveAnswer &&
      !savedMessages.some((item) => item.role === 'assistant' && item.content === liveAnswer),
  )

  return (
    <Row gutter={16} className="page-grid">
      <Col span={7}>
        <Card className="panel" title="会话">
          <Button icon={<PlusOutlined />} block type="primary" onClick={() => createSession.mutate('新的智能体会话')}>
            新建会话
          </Button>
          <List
            className="session-list"
            dataSource={sessions.data ?? []}
            renderItem={(item: ChatSession) => (
              <List.Item className={item.id === activeSession ? 'selected-row' : ''} onClick={() => setActiveSession(item.id)}>
                <List.Item.Meta title={item.title} description={new Date(item.updatedAt).toLocaleString()} />
              </List.Item>
            )}
          />
        </Card>
      </Col>
      <Col span={17}>
        <Card className="panel chat-panel" title="SuperAgent">
          {!activeSession && <Alert type="info" message="先创建一个会话，再开始对话。" showIcon />}
          <div className="messages">
            {savedMessages.map((item: ChatMessage) => (
              <div key={item.id} className={`bubble ${item.role}`}>
                <Text strong>{item.role === 'user' ? '你' : 'SuperAgent'}</Text>
                <Paragraph>{item.content}</Paragraph>
              </div>
            ))}
            {showLiveAnswer && (
              <div className="bubble assistant live">
                <Text strong>SuperAgent</Text>
                <Paragraph>{liveAnswer}</Paragraph>
              </div>
            )}
          </div>
          <Space.Compact className="chat-input">
            <Input.TextArea
              autoSize={{ minRows: 2, maxRows: 4 }}
              value={draft}
              disabled={!activeSession || streaming}
              onChange={(event) => setDraft(event.target.value)}
              onPressEnter={(event) => {
                if (!event.shiftKey) {
                  event.preventDefault()
                  send()
                }
              }}
              placeholder="例如：总结今天 AI Agent 方向最值得关注的热点"
            />
            <Button type="primary" loading={streaming} onClick={send}>
              发送
            </Button>
          </Space.Compact>
        </Card>
      </Col>
    </Row>
  )
}

function KeywordsPage() {
  const [form] = Form.useForm()
  const queryClient = useQueryClient()
  const keywords = useQuery({ queryKey: ['keywords'], queryFn: api.keywords })
  const createKeyword = useMutation({
    mutationFn: api.createKeyword,
    onSuccess: () => {
      message.success('关键词已创建')
      form.resetFields()
      queryClient.invalidateQueries({ queryKey: ['keywords'] })
    },
  })
  const runKeyword = useMutation({
    mutationFn: api.runKeyword,
    onSuccess: () => {
      message.success('采集完成')
      queryClient.invalidateQueries({ queryKey: ['hotItems'] })
    },
  })
  const updateKeyword = useMutation({
    mutationFn: ({ id, enabled }: { id: string; enabled: boolean }) => api.updateKeyword(id, { enabled }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['keywords'] }),
  })
  const columns: ColumnsType<HotKeyword> = [
    { title: '关键词', dataIndex: 'name' },
    { title: '说明', dataIndex: 'description' },
    { title: '间隔', dataIndex: 'intervalMinutes', render: (value) => `${value} 分钟` },
    {
      title: '启用',
      dataIndex: 'enabled',
      render: (_, row) => <Switch checked={row.enabled} onChange={(enabled) => updateKeyword.mutate({ id: row.id, enabled })} />,
    },
    {
      title: '操作',
      render: (_, row) => (
        <Button icon={<PlayCircleOutlined />} loading={runKeyword.isPending} onClick={() => runKeyword.mutate(row.id)}>
          手动采集
        </Button>
      ),
    },
  ]
  return (
    <Row gutter={16}>
      <Col span={8}>
        <Card className="panel" title="新增监控">
          <Form form={form} layout="vertical" onFinish={(values) => createKeyword.mutate(values)}>
            <Form.Item name="name" label="关键词" rules={[{ required: true }]}>
              <Input placeholder="AI Agent" />
            </Form.Item>
            <Form.Item name="description" label="监控说明">
              <Input.TextArea placeholder="关注框架发布、产品变化、模型能力更新" />
            </Form.Item>
            <Form.Item name="intervalMinutes" label="监控间隔" initialValue={360}>
              <InputNumber min={15} addonAfter="分钟" />
            </Form.Item>
            <Button type="primary" htmlType="submit" block icon={<PlusOutlined />} loading={createKeyword.isPending}>
              创建关键词
            </Button>
          </Form>
        </Card>
      </Col>
      <Col span={16}>
        <Card className="panel" title="关键词列表">
          <Table rowKey="id" columns={columns} dataSource={keywords.data ?? []} pagination={false} />
        </Card>
      </Col>
    </Row>
  )
}

function HotItemsPage() {
  const [keyword, setKeyword] = useState('')
  const items = useQuery({ queryKey: ['hotItems', keyword], queryFn: () => api.hotItems(keyword) })
  const columns: ColumnsType<HotItem> = [
    { title: '来源', dataIndex: 'source', width: 120, render: (value) => <Tag>{value}</Tag> },
    { title: '标题', dataIndex: 'title', render: (value, row) => <a href={row.url} target="_blank" rel="noreferrer">{value}</a> },
    { title: '相关', dataIndex: 'relevanceScore', width: 90, render: scoreCell },
    { title: '重要', dataIndex: 'importanceScore', width: 90, render: scoreCell },
    { title: '可信', dataIndex: 'credibilityScore', width: 90, render: scoreCell },
  ]
  return (
    <Card className="panel" title="热点结果">
      <Space className="toolbar">
        <Input.Search placeholder="筛选关键词" value={keyword} onChange={(event) => setKeyword(event.target.value)} allowClear />
      </Space>
      <Table
        rowKey="id"
        columns={columns}
        dataSource={items.data ?? []}
        expandable={{ expandedRowRender: (row) => <div className="detail"><Paragraph>{row.summary}</Paragraph><Text type="secondary">{row.reason}</Text></div> }}
      />
    </Card>
  )
}

function ReportsPage() {
  const [keyword, setKeyword] = useState('')
  const queryClient = useQueryClient()
  const reports = useQuery({ queryKey: ['reports'], queryFn: api.reports })
  const create = useMutation({
    mutationFn: api.createHotReport,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['reports'] }),
  })
  const selected = reports.data?.[0]
  return (
    <Row gutter={16}>
      <Col span={7}>
        <Card className="panel" title="生成报告">
          <Space direction="vertical" className="full">
            <Input value={keyword} onChange={(event) => setKeyword(event.target.value)} placeholder="可选：AI Agent" />
            <Button type="primary" block loading={create.isPending} onClick={() => create.mutate(keyword)}>
              生成 Markdown 报告
            </Button>
          </Space>
          <List
            className="session-list"
            dataSource={reports.data ?? []}
            renderItem={(item: Report) => (
              <List.Item>
                <List.Item.Meta title={item.title} description={new Date(item.createdAt).toLocaleString()} />
              </List.Item>
            )}
          />
        </Card>
      </Col>
      <Col span={17}>
        <Card className="panel markdown-panel" title={selected?.title ?? '报告预览'}>
          {selected ? <ReactMarkdown remarkPlugins={[remarkGfm]}>{selected.markdown}</ReactMarkdown> : <Alert type="info" message="生成一份报告后在这里预览。" showIcon />}
        </Card>
      </Col>
    </Row>
  )
}

function SettingsPage() {
  const status = useQuery({ queryKey: ['status'], queryFn: api.status })
  const smoke = useMutation({ mutationFn: api.pgvectorSmoke })
  const rows = useMemo(() => {
    const data = status.data
    return [
      ['DeepSeek', data?.deepseekConfigured ? '已配置' : '未配置'],
      ['模型', data?.model ?? '-'],
      ['数据库', data?.databaseReachable ? '可连接' : '不可连接'],
      ['pgvector', data?.pgvectorReady ? '已启用' : '未就绪'],
      ['文件存储', data?.storageRoot ?? '-'],
    ]
  }, [status.data])
  return (
    <Row gutter={16}>
      <Col span={12}>
        <Card className="panel" title="系统状态">
          <List dataSource={rows} renderItem={(row) => <List.Item><Text strong>{row[0]}</Text><Tag>{row[1]}</Tag></List.Item>} />
        </Card>
      </Col>
      <Col span={12}>
        <Card className="panel" title="pgvector Smoke Test">
          <Button type="primary" onClick={() => smoke.mutate()} loading={smoke.isPending}>
            写入并查询测试向量
          </Button>
          <List
            dataSource={smoke.data ?? []}
            renderItem={(item) => (
              <List.Item>
                <Text>{item.title}</Text>
                <Tag color="green">{item.distance.toFixed(4)}</Tag>
              </List.Item>
            )}
          />
        </Card>
      </Col>
    </Row>
  )
}

function scoreCell(value: number) {
  return <Progress percent={value} size="small" showInfo={false} strokeColor={value > 70 ? '#176b5d' : '#c38b2b'} />
}
