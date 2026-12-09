import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, Col, Descriptions, Form, Image, Input, InputNumber, List, Row, Select, Space, Table, Tag, Typography } from 'antd'
import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { contentApi } from '@/backoffice/api/content'
import { operationApi } from '@/backoffice/api/operation'
import type { ExternalIdRow, LocalizationRow, Provider, TmdbCandidate } from '@/backoffice/api/types'
import { RequestApprovalModal } from '@/backoffice/components/RequestApprovalModal'
import { errorMessage, usePermission } from '@/backoffice/platform'
import { genreLabel, label, languageLabel, linkMethodLabel, providerLabel, titleStatusLabel, titleTypeLabel } from '@/backoffice/utils/labels'
import { ContentErrorAlert } from './ContentErrorAlert'
import { EpisodeGapCard } from './EpisodeGapCard'
import { fmtDate } from '@/backoffice/utils/time'
import { boPath } from '@/backoffice/routes'

const providers: Provider[] = ['TMDB_MOVIE', 'TMDB_TV', 'IMDB', 'KOBIS']

interface LinkTarget {
  provider: Provider
  externalId: string
}

export function ContentDetailPage() {
  const titleId = Number(useParams().id)
  const { can } = usePermission()
  const canWrite = can('content:write')
  const [target, setTarget] = useState<LinkTarget | null>(null)
  const [search, setSearch] = useState<{ query: string; year?: number } | null>(null)

  const detail = useQuery({ queryKey: ['content', 'title', titleId], queryFn: () => contentApi.detail(titleId), enabled: titleId > 0 })
  const tmdb = useQuery({ queryKey: ['content', 'tmdb', titleId], queryFn: () => contentApi.tmdb(titleId), enabled: titleId > 0 })
  const exposure = useQuery({
    queryKey: ['exposure', titleId],
    queryFn: () => operationApi.exposure(titleId),
    enabled: titleId > 0 && can('issue:read'),
  })
  const titleType = detail.data?.title.titleType ?? 'MOVIE'
  const candidates = useQuery({
    queryKey: ['content', 'tmdbSearch', titleType, search],
    queryFn: () => contentApi.searchTmdb(titleType, search!.query, search!.year),
    enabled: search !== null && search.query !== '',
  })

  if (detail.error) return <ContentErrorAlert error={detail.error} />
  const d = detail.data
  const existing = (p: Provider) => d?.externalIds.find((x) => x.provider === p)
  const openProviders = providers.filter((p) => !existing(p))

  const startSearch = () => {
    if (!d) return
    const year = d.title.releaseDate ? Number(d.title.releaseDate.slice(0, 4)) : undefined
    setSearch({ query: d.title.originalTitle, year })
  }

  return (
    <Space direction="vertical" size="large" style={{ width: '100%' }}>
      <Card loading={detail.isLoading} title={d?.title.originalTitle} extra={<Link to={boPath('/contents')}>목록으로</Link>}>
        {d && (
          <Row gutter={[24, 16]} wrap={true}>
            {tmdb.data?.posterUrl && (
              <Col flex="none" className="bo-poster">
                <Image src={tmdb.data.posterUrl} width={120} alt="포스터" />
              </Col>
            )}
            <Col flex="1 1 280px" style={{ minWidth: 0 }}>
            <Descriptions column={{ xs: 1, sm: 1, md: 2, lg: 2, xl: 3, xxl: 3 }} size="small">
              <Descriptions.Item label="유형">{label(titleTypeLabel, d.title.titleType)}</Descriptions.Item>
              <Descriptions.Item label="원래 언어">{label(languageLabel, d.title.originalLanguage) || '-'}</Descriptions.Item>
              <Descriptions.Item label="공개일">{fmtDate(d.title.releaseDate)}</Descriptions.Item>
              <Descriptions.Item label="상영 시간">{d.title.runtimeMin ? `${d.title.runtimeMin}분` : '-'}</Descriptions.Item>
              <Descriptions.Item label="상태">{label(titleStatusLabel, d.title.status)}</Descriptions.Item>
              <Descriptions.Item label="장르">{d.genres.map((g) => genreLabel[g] ?? g).join(', ') || '-'}</Descriptions.Item>
              <Descriptions.Item label="서비스 노출">
                {exposure.data ? (
                  exposure.data.exposed ? (
                    <Tag color="green">보이는 중</Tag>
                  ) : (
                    <Space>
                      <Tag color="red">숨김</Tag>
                      {exposure.data.reason}
                      {exposure.data.issueId && <Link to={boPath(`/issues/${exposure.data.issueId}`)}>관련 이슈 보기</Link>}
                    </Space>
                  )
                ) : (
                  '-'
                )}
              </Descriptions.Item>
            </Descriptions>
            </Col>
          </Row>
        )}
      </Card>

      <Card title="다른 사이트 연결">
        <Table<ExternalIdRow>
          size="small"
          rowKey="provider"
          pagination={false}
          scroll={{ x: 'max-content' }}
          dataSource={d?.externalIds ?? []}
          locale={{ emptyText: '이어 둔 사이트가 없습니다' }}
          columns={[
            { title: '사이트', dataIndex: 'provider', width: 150, render: (v: string) => label(providerLabel, v) },
            { title: '번호', dataIndex: 'externalId' },
            { title: '이은 방법', dataIndex: 'matchMethod', width: 140, render: (v: string) => label(linkMethodLabel, v) },
            { title: '확인', dataIndex: 'verified', width: 90, align: 'right', render: (v: boolean) => (v ? <Tag color="green">확인함</Tag> : <Tag>확인 전</Tag>) },
          ]}
        />
        {canWrite && (
          <Form<LinkTarget>
            layout="inline"
            className="bo-actions-form"
            style={{ marginTop: 16 }}
            onFinish={(v) => setTarget({ provider: v.provider, externalId: v.externalId.trim() })}
          >
            <Form.Item name="provider" rules={[{ required: true, message: '사이트를 고르세요' }]}>
              <Select
                placeholder={openProviders.length ? '사이트' : '모두 이어짐'}
                disabled={!openProviders.length}
                style={{ width: 160 }}
                options={openProviders.map((p) => ({ value: p, label: label(providerLabel, p) }))}
              />
            </Form.Item>
            <Form.Item name="externalId" rules={[{ required: true, message: '번호를 넣으세요' }]}>
              <Input placeholder="번호" style={{ width: 200, maxWidth: '100%' }} />
            </Form.Item>
            <Button htmlType="submit" disabled={!openProviders.length}>
              연결 승인 요청
            </Button>
          </Form>
        )}
        {canWrite && (
          <Typography.Paragraph type="secondary" style={{ marginTop: 8, marginBottom: 0 }}>
            이미 이어 둔 번호는 바꾸지 않습니다. 비어 있는 사이트만 이을 수 있고, 승인을 받은 뒤에 이어집니다.
          </Typography.Paragraph>
        )}
      </Card>

      <Card
        title="TMDB에서 같은 작품 찾기"
        extra={
          <Space>
            <Button onClick={startSearch} disabled={!d}>
              찾기
            </Button>
          </Space>
        }
      >
        {tmdb.data?.linked && (
          <Alert
            type="info"
            style={{ marginBottom: 12 }}
            message={`이미 이어져 있습니다: ${tmdb.data.title ?? ''}`}
          />
        )}
        {search && (
          <Space style={{ marginBottom: 12 }} wrap>
            <Input.Search
              defaultValue={search.query}
              style={{ width: 280 }}
              onSearch={(q) => setSearch({ ...search, query: q.trim() })}
              placeholder="작품 이름"
            />
            <InputNumber
              placeholder="연도"
              value={search.year}
              onChange={(y) => setSearch({ ...search, year: y ?? undefined })}
              min={1900}
              max={2100}
            />
          </Space>
        )}
        {candidates.error && <Alert type="error" message={errorMessage(candidates.error)} />}
        <List<TmdbCandidate>
          loading={candidates.isFetching}
          dataSource={candidates.data ?? []}
          locale={{ emptyText: search ? '맞는 작품이 없습니다' : '찾기를 누르면 원래 제목과 연도로 찾습니다' }}
          renderItem={(c) => {
            const linkedElsewhere = c.linkedTitleId !== null && c.linkedTitleId !== titleId
            const linkedHere = c.linkedTitleId === titleId
            const providerTaken = !linkedHere && Boolean(existing(c.provider))
            return (
              <List.Item
                actions={
                  canWrite
                    ? [
                        <Button
                          key="link"
                          size="small"
                          disabled={linkedHere || providerTaken || linkedElsewhere}
                          onClick={() => setTarget({ provider: c.provider, externalId: String(c.tmdbId) })}
                        >
                          {linkedHere ? '이어짐' : providerTaken ? '다른 작품과 이어짐' : '연결 승인 요청'}
                        </Button>,
                      ]
                    : []
                }
              >
                <List.Item.Meta
                  avatar={c.posterUrl ? <Image src={c.posterUrl} width={48} preview={false} alt="" /> : undefined}
                  title={
                    <Space wrap>
                      {c.title ?? c.originalTitle}
                      <Typography.Text type="secondary">{c.originalTitle}</Typography.Text>
                      <Tag>{label(providerLabel, c.provider)}</Tag>
                      {c.date && <Tag>{c.date}</Tag>}
                      {linkedElsewhere && <Link to={boPath(`/contents/${c.linkedTitleId}`)}>다른 작품에 이어짐</Link>}
                    </Space>
                  }
                  description={<Typography.Paragraph ellipsis={{ rows: 2 }} style={{ margin: 0 }}>{c.overview}</Typography.Paragraph>}
                />
              </List.Item>
            )
          }}
        />
      </Card>

      {tmdb.data?.provider === 'TMDB_TV' && (
        <EpisodeGapCard titleId={titleId} seasons={tmdb.data.seasons ?? 1} canWrite={canWrite} />
      )}

      <Card title="나라별 제목과 줄거리">
        <Table<LocalizationRow>
          size="small"
          rowKey="langCode"
          pagination={false}
          tableLayout="fixed"
          scroll={{ x: 720 }}
          dataSource={d?.localizations ?? []}
          columns={[
            { title: '언어', dataIndex: 'langCode', width: 90, render: (v: string) => label(languageLabel, v) },
            { title: '제목', dataIndex: 'localTitle', width: 200, ellipsis: true },
            { title: '줄거리', dataIndex: 'overview', render: (v: string | null) => <Typography.Paragraph ellipsis={{ rows: 2, tooltip: v }} style={{ margin: 0 }}>{v}</Typography.Paragraph> },
            { title: '어디서 왔나', dataIndex: 'source', width: 130, render: (v: string) => label(linkMethodLabel, v) },
          ]}
        />
      </Card>

      {target && (
        <RequestApprovalModal
          open
          toolName="content_link_external_id"
          title="다른 사이트 연결 승인 요청"
          args={{
            entityType: 'TITLE',
            entityId: titleId,
            provider: target.provider,
            externalId: target.externalId,
          }}
          onClose={() => setTarget(null)}
        />
      )}
    </Space>
  )
}
